package zin.rashidi.boot.security.methodauthorization.audit;

import java.time.Instant;

public record AuditEventRecord(
        Long id,
        String eventType,
        String actor,
        String target,
        String detail,
        Instant occurredAt
) {
}
