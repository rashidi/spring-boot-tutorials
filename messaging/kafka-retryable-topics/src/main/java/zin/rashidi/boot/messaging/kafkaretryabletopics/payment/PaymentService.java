package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

import java.time.Instant;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PaymentService implements PaymentOperations {

    private final PaymentRepository repository;
    private final KafkaTemplate<String, PaymentMessage> kafkaTemplate;

    PaymentService(PaymentRepository repository, KafkaTemplate<String, PaymentMessage> kafkaTemplate) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public PaymentRecord submit(PaymentRequest request) {
        var saved = repository.save(new Payment(
                null,
                request.reference(),
                request.amount(),
                request.currency(),
                PaymentStatus.PENDING,
                0,
                null,
                Instant.now()
        ));

        kafkaTemplate.send(PaymentTopics.PAYMENT_REQUESTS, String.valueOf(saved.id()), saved.toMessage());
        return saved.toRecord();
    }

    @Override
    public PaymentRecord findById(Long id) {
        return requirePayment(id).toRecord();
    }

    @Override
    @Transactional
    public void recordAttempt(Long paymentId) {
        var payment = requirePayment(paymentId);
        repository.save(payment.withIncrementedAttempts(Instant.now()));
    }

    @Override
    @Transactional
    public void markSettled(Long paymentId) {
        var payment = requirePayment(paymentId);
        repository.save(payment.asSettled(Instant.now()));
    }

    @Override
    @Transactional
    public void markDeadLettered(Long paymentId, String failureReason) {
        var payment = requirePayment(paymentId);
        repository.save(payment.asDeadLettered(failureReason, Instant.now()));
    }

    @Override
    public void republishForReplay(Long paymentId) {
        var replayed = repository.save(requirePayment(paymentId).asReplayed(Instant.now()));
        kafkaTemplate.send(PaymentTopics.PAYMENT_REQUESTS, String.valueOf(replayed.id()), replayed.toMessage());
    }

    private Payment requirePayment(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));
    }

}
