package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

import org.springframework.data.repository.ListCrudRepository;

interface PaymentRepository extends ListCrudRepository<Payment, Long> {
}
