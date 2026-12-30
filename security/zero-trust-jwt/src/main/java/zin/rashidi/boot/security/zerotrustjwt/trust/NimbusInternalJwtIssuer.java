package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.nimbusds.jose.jwk.RSAKey;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

@Component
class NimbusInternalJwtIssuer implements InternalJwtIssuer {

    private final JwtEncoder jwtEncoder;
    private final RSAKey internalSigningRsaKey;
    private final ZeroTrustSecurityProperties properties;

    NimbusInternalJwtIssuer(
            JwtEncoder jwtEncoder,
            RSAKey internalSigningRsaKey,
            ZeroTrustSecurityProperties properties
    ) {
        this.jwtEncoder = jwtEncoder;
        this.internalSigningRsaKey = internalSigningRsaKey;
        this.properties = properties;
    }

    @Override
    public IssuedInternalToken issue(DelegatedTokenRequest request) {
        var now = Instant.now();
        var expiresAt = now.plus(properties.internalTokenTtl());
        var tokenId = UUID.randomUUID().toString();
        var scopeValue = String.join(" ", request.scopes().stream().sorted().toList());

        var header = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId(internalSigningRsaKey.getKeyID())
                .type("JWT")
                .build();

        var claims = JwtClaimsSet.builder()
                .issuer(properties.internalIssuer())
                .subject(request.subject())
                .audience(List.of(request.audience()))
                .id(tokenId)
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(expiresAt)
                .claim(ZeroTrustClaims.CLAIM_TENANT, request.tenant())
                .claim(ZeroTrustClaims.CLAIM_SCOPE, scopeValue)
                .claim(ZeroTrustClaims.CLAIM_ACTOR, Map.of(ZeroTrustClaims.CLAIM_ACTOR_SUBJECT, request.actorId()))
                .build();

        var encoded = jwtEncoder.encode(JwtEncoderParameters.from(header, claims));
        return new IssuedInternalToken(encoded.getTokenValue(), tokenId, expiresAt);
    }

}
