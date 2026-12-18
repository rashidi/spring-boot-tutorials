package zin.rashidi.boot.core.cloudgateway.resilience;

import java.time.Instant;

public record GatewayFallbackEvent(
        String service,
        String originalPath,
        String correlationId,
        String reason,
        Instant occurredAt
) {
}
