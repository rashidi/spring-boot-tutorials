package zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter;

import java.math.BigDecimal;
import java.time.Instant;

public record DeadLetterSummary(
        Long id,
        Long paymentId,
        String reference,
        BigDecimal amount,
        String currency,
        String originalTopic,
        String exceptionType,
        String errorMessage,
        DeadLetterStatus status,
        Instant capturedAt,
        Instant replayedAt
) {
}
