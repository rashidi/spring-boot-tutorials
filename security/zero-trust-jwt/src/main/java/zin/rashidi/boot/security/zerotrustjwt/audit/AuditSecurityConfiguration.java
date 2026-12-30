package zin.rashidi.boot.security.zerotrustjwt.audit;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import zin.rashidi.boot.security.zerotrustjwt.trust.InternalJwtDecoderFactory;
import zin.rashidi.boot.security.zerotrustjwt.trust.SecurityProblemWriter;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustClaims;

@Configuration(proxyBeanMethods = false)
class AuditSecurityConfiguration {

    @Bean
    @Order(3)
    SecurityFilterChain auditSecurityFilterChain(
            HttpSecurity http,
            InternalJwtDecoderFactory decoderFactory,
            SecurityProblemWriter problemWriter
    ) throws Exception {
        var auditJwtDecoder = decoderFactory.forInternalAudience(ZeroTrustClaims.AUDIENCE_AUDIT);
        return http
                .securityMatcher("/internal/audit/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.decoder(auditJwtDecoder))
                        .authenticationEntryPoint((request, response, authException) ->
                                problemWriter.writeUnauthorized(
                                        request,
                                        response,
                                        "Valid delegated internal JWT for audit-service required"
                                ))
                )
                .exceptionHandling(ex -> ex.accessDeniedHandler((request, response, accessDeniedException) ->
                        problemWriter.writeForbidden(
                                request,
                                response,
                                "Insufficient scope for audit log access"
                        )))
                .build();
    }

}
