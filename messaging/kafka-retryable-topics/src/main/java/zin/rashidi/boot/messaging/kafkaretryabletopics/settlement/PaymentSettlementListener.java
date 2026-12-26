package zin.rashidi.boot.messaging.kafkaretryabletopics.settlement;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.annotation.BackOff;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.DltStrategy;
import org.springframework.kafka.retrytopic.TopicSuffixingStrategy;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import zin.rashidi.boot.messaging.kafkaretryabletopics.payment.PaymentMessage;
import zin.rashidi.boot.messaging.kafkaretryabletopics.payment.PaymentOperations;
import zin.rashidi.boot.messaging.kafkaretryabletopics.payment.PaymentTopics;

@Component
class PaymentSettlementListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentSettlementListener.class);

    private final PaymentOperations paymentOperations;
    private final SettlementGatewayClient settlementGatewayClient;
    private final ApplicationEventPublisher eventPublisher;

    PaymentSettlementListener(
            PaymentOperations paymentOperations,
            SettlementGatewayClient settlementGatewayClient,
            ApplicationEventPublisher eventPublisher
    ) {
        this.paymentOperations = paymentOperations;
        this.settlementGatewayClient = settlementGatewayClient;
        this.eventPublisher = eventPublisher;
    }

    @RetryableTopic(
            attempts = "${app.kafka.retry.attempts:3}",
            backOff = @BackOff(
                    delayString = "${app.kafka.retry.delay-ms:200}",
                    multiplierString = "${app.kafka.retry.multiplier:2.0}",
                    maxDelayString = "${app.kafka.retry.max-delay-ms:1000}"
            ),
            autoCreateTopics = "true",
            numPartitions = "1",
            replicationFactor = "1",
            topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
            dltStrategy = DltStrategy.FAIL_ON_ERROR,
            exclude = PermanentPaymentException.class
    )
    @KafkaListener(topics = PaymentTopics.PAYMENT_REQUESTS, groupId = "${spring.kafka.consumer.group-id}")
    void onPayment(
            PaymentMessage message,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String receivedTopic
    ) {
        log.info("Processing payment {} from topic {}", message.reference(), receivedTopic);
        paymentOperations.recordAttempt(message.paymentId());
        settlementGatewayClient.settle(message);
        paymentOperations.markSettled(message.paymentId());
    }

    @DltHandler
    void onDeadLetter(
            PaymentMessage message,
            @Header(KafkaHeaders.ORIGINAL_TOPIC) String originalTopic,
            @Header(KafkaHeaders.EXCEPTION_CAUSE_FQCN) String exceptionCauseFqcn,
            @Header(KafkaHeaders.EXCEPTION_MESSAGE) String exceptionMessage
    ) {
        log.warn("Payment {} routed to DLT from topic {} due to {}: {}",
                message.reference(), originalTopic, exceptionCauseFqcn, exceptionMessage);
        paymentOperations.markDeadLettered(message.paymentId(), exceptionMessage);
        eventPublisher.publishEvent(new DeadLetterCapturedEvent(
                message.paymentId(),
                message.reference(),
                message.amount(),
                message.currency(),
                originalTopic,
                exceptionCauseFqcn,
                exceptionMessage,
                Instant.now()
        ));
    }

}
