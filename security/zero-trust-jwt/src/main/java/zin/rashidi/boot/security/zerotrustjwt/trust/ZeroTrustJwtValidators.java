package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.util.List;
import java.util.Map;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.stereotype.Component;

@Component
class ZeroTrustJwtValidators {

    OAuth2TokenValidator<Jwt> externalGatewayValidator(String expectedIssuer, String expectedAudience) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(expectedIssuer),
                audienceValidator(expectedAudience),
                tenantValidator()
        );
    }

    OAuth2TokenValidator<Jwt> internalServiceValidator(
            String expectedIssuer,
            String expectedAudience,
            String expectedActor
    ) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(expectedIssuer),
                audienceValidator(expectedAudience),
                tenantValidator(),
                actorValidator(expectedActor)
        );
    }

    private OAuth2TokenValidator<Jwt> audienceValidator(String expectedAudience) {
        return new JwtClaimValidator<>(
                JwtClaimNames.AUD,
                aud -> {
                    if (aud instanceof List<?> list) {
                        return list.contains(expectedAudience);
                    }
                    if (aud instanceof String singleAudience) {
                        return expectedAudience.equals(singleAudience);
                    }
                    return false;
                }
        );
    }

    private OAuth2TokenValidator<Jwt> tenantValidator() {
        return new JwtClaimValidator<>(
                ZeroTrustClaims.CLAIM_TENANT,
                tenant -> tenant instanceof String value && !value.isBlank()
        );
    }

    private OAuth2TokenValidator<Jwt> actorValidator(String expectedActor) {
        return new JwtClaimValidator<>(
                ZeroTrustClaims.CLAIM_ACTOR,
                actClaim -> actClaim instanceof Map<?, ?> actorMap
                        && expectedActor.equals(actorMap.get(ZeroTrustClaims.CLAIM_ACTOR_SUBJECT))
        );
    }

}
