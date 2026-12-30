package zin.rashidi.boot.security.zerotrustjwt.gateway;

import java.time.Instant;
import java.util.Set;

public record TokenExchangedEvent(
        String subject,
        String actor,
        String tenant,
        String targetAudience,
        Set<String> grantedScopes,
        String correlationId,
        Instant occurredAt
) {
}
