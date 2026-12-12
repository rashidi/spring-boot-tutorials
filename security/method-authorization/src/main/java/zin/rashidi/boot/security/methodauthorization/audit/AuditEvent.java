package zin.rashidi.boot.security.methodauthorization.audit;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

@Table("security_audit_events")
record AuditEvent(
        @Id Long id,
        String eventType,
        String actor,
        String target,
        String detail,
        Instant occurredAt
) {
}
