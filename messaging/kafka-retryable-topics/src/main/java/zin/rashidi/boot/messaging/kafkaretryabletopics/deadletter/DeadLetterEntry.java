package zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("dead_letter_entries")
record DeadLetterEntry(
        @Id Long id,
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

    DeadLetterEntry asReplayed(Instant timestamp) {
        return new DeadLetterEntry(
                id,
                paymentId,
                reference,
                amount,
                currency,
                originalTopic,
                exceptionType,
                errorMessage,
                DeadLetterStatus.REPLAYED,
                capturedAt,
                timestamp
        );
    }

    DeadLetterSummary toSummary() {
        return new DeadLetterSummary(
                id,
                paymentId,
                reference,
                amount,
                currency,
                originalTopic,
                exceptionType,
                errorMessage,
                status,
                capturedAt,
                replayedAt
        );
    }

}
