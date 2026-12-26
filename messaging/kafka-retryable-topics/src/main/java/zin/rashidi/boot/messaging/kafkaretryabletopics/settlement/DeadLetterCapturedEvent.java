package zin.rashidi.boot.messaging.kafkaretryabletopics.settlement;

import java.math.BigDecimal;
import java.time.Instant;

public record DeadLetterCapturedEvent(
        Long paymentId,
        String reference,
        BigDecimal amount,
        String currency,
        String originalTopic,
        String exceptionType,
        String errorMessage,
        Instant capturedAt
) {
}
