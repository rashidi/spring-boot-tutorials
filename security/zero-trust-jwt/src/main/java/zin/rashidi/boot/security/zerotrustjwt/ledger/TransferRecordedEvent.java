package zin.rashidi.boot.security.zerotrustjwt.ledger;

import java.math.BigDecimal;
import java.time.Instant;

public record TransferRecordedEvent(
        String sourceAccountNumber,
        String targetAccountNumber,
        BigDecimal amount,
        String tenantId,
        String subject,
        String actor,
        String correlationId,
        Instant occurredAt
) {
}
