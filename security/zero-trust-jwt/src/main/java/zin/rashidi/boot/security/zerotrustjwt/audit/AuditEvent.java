package zin.rashidi.boot.security.zerotrustjwt.audit;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("security_audit_events")
record AuditEvent(
        @Id Long id,
        String eventType,
        String subject,
        String actor,
        String tenant,
        String targetService,
        String correlationId,
        String detail,
        Instant occurredAt
) {

    AuditEventRecord toRecord() {
        return new AuditEventRecord(
                id,
                eventType,
                subject,
                actor,
                tenant,
                targetService,
                correlationId,
                detail,
                occurredAt
        );
    }

}
