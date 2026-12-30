package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Given ZeroTrustJwtValidators enforcing issuer, audience, tenant, and actor claims")
class ZeroTrustJwtValidatorsTests {

    private final ZeroTrustJwtValidators validators = new ZeroTrustJwtValidators();

    @Test
    @DisplayName("When an external gateway JWT has missing, non-string, or wrong audience or invalid tenant, Then validation fails while single-string audience succeeds")
    void validatesExternalGatewayAudienceAndTenantEdgeCases() {
        var validator = validators.externalGatewayValidator("https://idp.example.com", ZeroTrustClaims.AUDIENCE_GATEWAY);

        var missingAudience = jwtBuilder("https://idp.example.com")
                .claim(ZeroTrustClaims.CLAIM_TENANT, "tenant-a")
                .build();
        assertThat(validator.validate(missingAudience).hasErrors()).isTrue();

        var singleStringMatchingAudience = jwtBuilder("https://idp.example.com")
                .claim(JwtClaimNames.AUD, ZeroTrustClaims.AUDIENCE_GATEWAY)
                .claim(ZeroTrustClaims.CLAIM_TENANT, "tenant-a")
                .build();
        assertThat(validator.validate(singleStringMatchingAudience).hasErrors()).isFalse();

        var singleStringWrongAudience = jwtBuilder("https://idp.example.com")
                .claim(JwtClaimNames.AUD, "other-service")
                .claim(ZeroTrustClaims.CLAIM_TENANT, "tenant-a")
                .build();
        assertThat(validator.validate(singleStringWrongAudience).hasErrors()).isTrue();

        var numericAudience = jwtBuilder("https://idp.example.com")
                .claim(JwtClaimNames.AUD, 12345)
                .claim(ZeroTrustClaims.CLAIM_TENANT, "tenant-a")
                .build();
        assertThat(validator.validate(numericAudience).hasErrors()).isTrue();

        var missingTenant = jwtBuilder("https://idp.example.com")
                .audience(List.of(ZeroTrustClaims.AUDIENCE_GATEWAY))
                .build();
        assertThat(validator.validate(missingTenant).hasErrors()).isTrue();

        var nonStringTenant = jwtBuilder("https://idp.example.com")
                .audience(List.of(ZeroTrustClaims.AUDIENCE_GATEWAY))
                .claim(ZeroTrustClaims.CLAIM_TENANT, 42)
                .build();
        assertThat(validator.validate(nonStringTenant).hasErrors()).isTrue();

        var blankTenant = jwtBuilder("https://idp.example.com")
                .audience(List.of(ZeroTrustClaims.AUDIENCE_GATEWAY))
                .claim(ZeroTrustClaims.CLAIM_TENANT, "   ")
                .build();
        assertThat(validator.validate(blankTenant).hasErrors()).isTrue();
    }

    @Test
    @DisplayName("When an internal JWT omits the RFC 8693 actor claim or uses a non-map actor claim, Then validation fails")
    void rejectsInternalJwtWithMissingOrMalformedActorClaim() {
        var validator = validators.internalServiceValidator(
                "https://gateway.internal",
                ZeroTrustClaims.AUDIENCE_LEDGER,
                "edge-gateway"
        );

        var missingActor = jwtBuilder("https://gateway.internal")
                .audience(List.of(ZeroTrustClaims.AUDIENCE_LEDGER))
                .claim(ZeroTrustClaims.CLAIM_TENANT, "tenant-a")
                .build();
        assertThat(validator.validate(missingActor).hasErrors()).isTrue();

        var stringActor = jwtBuilder("https://gateway.internal")
                .audience(List.of(ZeroTrustClaims.AUDIENCE_LEDGER))
                .claim(ZeroTrustClaims.CLAIM_TENANT, "tenant-a")
                .claim(ZeroTrustClaims.CLAIM_ACTOR, "edge-gateway")
                .build();
        assertThat(validator.validate(stringActor).hasErrors()).isTrue();

        var validInternal = jwtBuilder("https://gateway.internal")
                .audience(List.of(ZeroTrustClaims.AUDIENCE_LEDGER))
                .claim(ZeroTrustClaims.CLAIM_TENANT, "tenant-a")
                .claim(ZeroTrustClaims.CLAIM_ACTOR, Map.of(ZeroTrustClaims.CLAIM_ACTOR_SUBJECT, "edge-gateway"))
                .build();
        assertThat(validator.validate(validInternal).hasErrors()).isFalse();
    }

    private static Jwt.Builder jwtBuilder(String issuer) {
        var now = Instant.now();
        return Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .issuer(issuer)
                .subject("alice")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(30));
    }

}
