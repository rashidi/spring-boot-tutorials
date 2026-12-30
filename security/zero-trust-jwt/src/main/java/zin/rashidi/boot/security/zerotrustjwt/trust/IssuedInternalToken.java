package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.time.Instant;

public record IssuedInternalToken(
        String tokenValue,
        String tokenId,
        Instant expiresAt
) {
}
