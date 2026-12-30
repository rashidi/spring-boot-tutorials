package zin.rashidi.boot.security.zerotrustjwt.gateway;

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
class GatewaySecurityConfiguration {

    @Bean
    @Order(1)
    SecurityFilterChain gatewaySecurityFilterChain(
            HttpSecurity http,
            InternalJwtDecoderFactory decoderFactory,
            SecurityProblemWriter problemWriter
    ) throws Exception {
        var externalJwtDecoder = decoderFactory.forExternalGateway();
        return http
                .securityMatcher("/api/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/ledger/**")
                        .hasAnyAuthority(
                                "SCOPE_" + ZeroTrustClaims.SCOPE_ACCOUNTS_READ,
                                "SCOPE_" + ZeroTrustClaims.SCOPE_ACCOUNTS_WRITE
                        )
                        .requestMatchers("/api/audit/**")
                        .hasAuthority("SCOPE_" + ZeroTrustClaims.SCOPE_AUDIT_READ)
                        .anyRequest().denyAll()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.decoder(externalJwtDecoder))
                        .authenticationEntryPoint((request, response, authException) ->
                                problemWriter.writeUnauthorized(
                                        request,
                                        response,
                                        "Valid external bearer JWT required by edge gateway"
                                ))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                problemWriter.writeForbidden(
                                        request,
                                        response,
                                        "External JWT lacks required scope for this gateway route"
                                ))
                )
                .build();
    }

}
