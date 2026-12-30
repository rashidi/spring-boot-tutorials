package zin.rashidi.boot.security.zerotrustjwt.trust;

import org.springframework.security.oauth2.jwt.JwtDecoder;

public interface InternalJwtDecoderFactory {

    JwtDecoder forExternalGateway();

    JwtDecoder forInternalAudience(String expectedAudience);

}
