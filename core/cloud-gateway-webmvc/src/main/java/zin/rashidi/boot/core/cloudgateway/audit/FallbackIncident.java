package zin.rashidi.boot.core.cloudgateway.audit;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("gateway_fallback_events")
record FallbackIncident(
        @Id Long id,
        String service,
        String originalPath,
        String correlationId,
        String reason,
        Instant occurredAt
) {
}
