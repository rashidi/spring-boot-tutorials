package zin.rashidi.boot.security.zerotrustjwt.ledger;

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
class LedgerSecurityConfiguration {

    @Bean
    @Order(2)
    SecurityFilterChain ledgerSecurityFilterChain(
            HttpSecurity http,
            InternalJwtDecoderFactory decoderFactory,
            SecurityProblemWriter problemWriter
    ) throws Exception {
        var ledgerJwtDecoder = decoderFactory.forInternalAudience(ZeroTrustClaims.AUDIENCE_LEDGER);
        return http
                .securityMatcher("/internal/ledger/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.decoder(ledgerJwtDecoder))
                        .authenticationEntryPoint((request, response, authException) ->
                                problemWriter.writeUnauthorized(
                                        request,
                                        response,
                                        "Valid delegated internal JWT for ledger-service required"
                                ))
                )
                .exceptionHandling(ex -> ex.accessDeniedHandler((request, response, accessDeniedException) ->
                        problemWriter.writeForbidden(
                                request,
                                response,
                                "Insufficient scope or tenant privileges for ledger operation"
                        )))
                .build();
    }

}
