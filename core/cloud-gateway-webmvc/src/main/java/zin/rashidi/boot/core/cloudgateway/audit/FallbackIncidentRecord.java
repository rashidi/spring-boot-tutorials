package zin.rashidi.boot.core.cloudgateway.audit;

import java.time.Instant;

public record FallbackIncidentRecord(
        Long id,
        String service,
        String originalPath,
        String correlationId,
        String reason,
        Instant occurredAt
) {
}
