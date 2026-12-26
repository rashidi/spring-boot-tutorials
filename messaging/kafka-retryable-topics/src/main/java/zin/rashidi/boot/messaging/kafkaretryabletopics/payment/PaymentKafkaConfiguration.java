package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration(proxyBeanMethods = false)
class PaymentKafkaConfiguration {

    @Bean
    NewTopic paymentRequestsTopic() {
        return TopicBuilder.name(PaymentTopics.PAYMENT_REQUESTS)
                .partitions(1)
                .replicas(1)
                .build();
    }

}
