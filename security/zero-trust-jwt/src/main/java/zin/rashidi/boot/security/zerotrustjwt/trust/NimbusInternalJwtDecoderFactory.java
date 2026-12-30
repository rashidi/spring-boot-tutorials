package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.util.concurrent.atomic.AtomicReference;

import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

@Component
class NimbusInternalJwtDecoderFactory implements InternalJwtDecoderFactory {

    private final ZeroTrustSecurityProperties properties;
    private final ZeroTrustJwtValidators validators;
    private final InternalTargetResolver targetResolver;

    NimbusInternalJwtDecoderFactory(
            ZeroTrustSecurityProperties properties,
            ZeroTrustJwtValidators validators,
            InternalTargetResolver targetResolver
    ) {
        this.properties = properties;
        this.validators = validators;
        this.targetResolver = targetResolver;
    }

    @Override
    public JwtDecoder forExternalGateway() {
        var decoder = NimbusJwtDecoder.withJwkSetUri(properties.externalJwkSetUri()).build();
        decoder.setJwtValidator(
                validators.externalGatewayValidator(properties.externalIssuer(), ZeroTrustClaims.AUDIENCE_GATEWAY)
        );
        return decoder;
    }

    @Override
    public JwtDecoder forInternalAudience(String expectedAudience) {
        var delegateRef = new AtomicReference<JwtDecoder>();
        return token -> delegateRef.updateAndGet(
                existing -> existing != null ? existing : createInternalDecoder(expectedAudience)
        ).decode(token);
    }

    private JwtDecoder createInternalDecoder(String expectedAudience) {
        var jwkSetUri = targetResolver.resolve(properties.internalJwkSetUri()).toString();
        var decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        decoder.setJwtValidator(validators.internalServiceValidator(
                properties.internalIssuer(),
                expectedAudience,
                properties.gatewayActorId()
        ));
        return decoder;
    }

}
