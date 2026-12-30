package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration(proxyBeanMethods = false)
class InternalSigningKeyConfiguration {

    static final String INTERNAL_KEY_ID = "gateway-signing-key-1";

    @Bean
    RSAKey internalSigningRsaKey() throws NoSuchAlgorithmException {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var keyPair = generator.generateKeyPair();
        return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                .privateKey((RSAPrivateKey) keyPair.getPrivate())
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .keyID(INTERNAL_KEY_ID)
                .build();
    }

    @Bean
    JwtEncoder internalJwtEncoder(RSAKey internalSigningRsaKey) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(internalSigningRsaKey)));
    }

    @Bean
    JWKSet internalPublicJwkSet(RSAKey internalSigningRsaKey) {
        return new JWKSet(internalSigningRsaKey.toPublicJWK());
    }

}
