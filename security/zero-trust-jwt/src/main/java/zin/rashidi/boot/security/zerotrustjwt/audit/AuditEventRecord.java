package zin.rashidi.boot.security.zerotrustjwt.audit;

import java.time.Instant;

public record AuditEventRecord(
        Long id,
        String eventType,
        String subject,
        String actor,
        String tenant,
        String targetService,
        String correlationId,
        String detail,
        Instant occurredAt
) {
}
