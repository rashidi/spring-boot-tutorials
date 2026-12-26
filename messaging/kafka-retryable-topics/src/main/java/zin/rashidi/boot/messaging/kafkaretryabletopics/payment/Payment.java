package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("payments")
record Payment(
        @Id Long id,
        String reference,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        int attempts,
        String failureReason,
        Instant updatedAt
) {

    Payment withIncrementedAttempts(Instant timestamp) {
        return new Payment(id, reference, amount, currency, status, attempts + 1, failureReason, timestamp);
    }

    Payment asSettled(Instant timestamp) {
        return new Payment(id, reference, amount, currency, PaymentStatus.SETTLED, attempts, null, timestamp);
    }

    Payment asDeadLettered(String reason, Instant timestamp) {
        return new Payment(id, reference, amount, currency, PaymentStatus.DEAD_LETTERED, attempts, reason, timestamp);
    }

    Payment asReplayed(Instant timestamp) {
        return new Payment(id, reference, amount, currency, PaymentStatus.PENDING, attempts, null, timestamp);
    }

    PaymentRecord toRecord() {
        return new PaymentRecord(id, reference, amount, currency, status, attempts, failureReason, updatedAt);
    }

    PaymentMessage toMessage() {
        return new PaymentMessage(id, reference, amount, currency);
    }

}
