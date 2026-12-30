package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.zero-trust")
public record ZeroTrustSecurityProperties(
        String externalIssuer,
        String externalJwkSetUri,
        String internalIssuer,
        String internalJwkSetUri,
        String gatewayActorId,
        Duration internalTokenTtl
) {
}
