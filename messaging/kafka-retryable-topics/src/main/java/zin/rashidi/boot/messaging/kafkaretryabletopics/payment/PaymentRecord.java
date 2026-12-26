package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentRecord(
        Long id,
        String reference,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        int attempts,
        String failureReason,
        Instant updatedAt
) {
}
