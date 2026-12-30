package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.util.Set;

public record DelegatedTokenRequest(
        String subject,
        String tenant,
        String audience,
        Set<String> scopes,
        String actorId
) {
}
