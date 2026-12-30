package zin.rashidi.boot.security.zerotrustjwt;

import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustClaims;

public final class ExternalIdentityProvider {

    public static final String EXTERNAL_ISSUER = "https://idp.rashidi.zin.my";
    private static final String EXTERNAL_KEY_ID = "external-idp-key-1";

    private final RSAKey rsaKey;
    private final NimbusJwtEncoder jwtEncoder;

    public ExternalIdentityProvider() {
        this.rsaKey = generateRsaKey(EXTERNAL_KEY_ID);
        this.jwtEncoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(this.rsaKey)));
    }

    public String publicJwksJson() {
        return new JWKSet(rsaKey.toPublicJWK()).toString();
    }

    public String issueAccessToken(String subject, String tenant, String scopes) {
        return issueToken(
                EXTERNAL_ISSUER,
                List.of(ZeroTrustClaims.AUDIENCE_GATEWAY),
                subject,
                tenant,
                scopes,
                Instant.now().minusSeconds(5),
                Instant.now().plusSeconds(300)
        );
    }

    public String issueToken(
            String issuer,
            List<String> audiences,
            String subject,
            String tenant,
            String scopes,
            Instant issuedAt,
            Instant expiresAt
    ) {
        var header = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId(rsaKey.getKeyID())
                .type("JWT")
                .build();

        var claimsBuilder = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(subject)
                .issuedAt(issuedAt)
                .notBefore(issuedAt)
                .expiresAt(expiresAt)
                .claim(ZeroTrustClaims.CLAIM_SCOPE, scopes);

        if (audiences != null) {
            claimsBuilder.audience(audiences);
        }
        if (tenant != null) {
            claimsBuilder.claim(ZeroTrustClaims.CLAIM_TENANT, tenant);
        }

        return jwtEncoder.encode(
                org.springframework.security.oauth2.jwt.JwtEncoderParameters.from(header, claimsBuilder.build())
        ).getTokenValue();
    }

    public String issueForgedTokenSignedByRogueKey(String subject, String tenant, String scopes) {
        var rogueKey = generateRsaKey("rogue-key-1");
        var rogueEncoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(rogueKey)));
        var now = Instant.now();
        var header = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId(rogueKey.getKeyID())
                .type("JWT")
                .build();
        var claims = JwtClaimsSet.builder()
                .issuer(EXTERNAL_ISSUER)
                .subject(subject)
                .audience(List.of(ZeroTrustClaims.AUDIENCE_GATEWAY))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim(ZeroTrustClaims.CLAIM_TENANT, tenant)
                .claim(ZeroTrustClaims.CLAIM_SCOPE, scopes)
                .build();
        return rogueEncoder.encode(
                org.springframework.security.oauth2.jwt.JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }

    private static RSAKey generateRsaKey(String keyId) {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            var keyPair = generator.generateKeyPair();
            return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                    .privateKey((RSAPrivateKey) keyPair.getPrivate())
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .keyID(keyId)
                    .build();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("RSA algorithm not available", ex);
        }
    }

}
