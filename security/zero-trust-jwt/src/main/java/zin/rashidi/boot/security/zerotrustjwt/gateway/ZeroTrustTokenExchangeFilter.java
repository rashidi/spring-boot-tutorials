package zin.rashidi.boot.security.zerotrustjwt.gateway;

import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;
import zin.rashidi.boot.security.zerotrustjwt.trust.DelegatedTokenRequest;
import zin.rashidi.boot.security.zerotrustjwt.trust.InternalJwtIssuer;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustClaims;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustSecurityProperties;

@Component
class ZeroTrustTokenExchangeFilter {

    private final InternalJwtIssuer internalJwtIssuer;
    private final ZeroTrustSecurityProperties securityProperties;
    private final ApplicationEventPublisher eventPublisher;

    ZeroTrustTokenExchangeFilter(
            InternalJwtIssuer internalJwtIssuer,
            ZeroTrustSecurityProperties securityProperties,
            ApplicationEventPublisher eventPublisher
    ) {
        this.internalJwtIssuer = internalJwtIssuer;
        this.securityProperties = securityProperties;
        this.eventPublisher = eventPublisher;
    }

    HandlerFilterFunction<ServerResponse, ServerResponse> exchangeFor(
            String targetAudience,
            Set<String> allowedScopes
    ) {
        return (request, next) -> {
            var externalJwt = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
            var subject = externalJwt.getSubject();
            var tenant = externalJwt.getClaimAsString(ZeroTrustClaims.CLAIM_TENANT);
            var downscoped = downscope(externalJwt.getClaimAsString(ZeroTrustClaims.CLAIM_SCOPE), allowedScopes);
            var actorId = securityProperties.gatewayActorId();
            var correlationId = resolveCorrelationId(request);

            var issued = internalJwtIssuer.issue(new DelegatedTokenRequest(
                    subject,
                    tenant,
                    targetAudience,
                    downscoped,
                    actorId
            ));

            eventPublisher.publishEvent(new TokenExchangedEvent(
                    subject,
                    actorId,
                    tenant,
                    targetAudience,
                    downscoped,
                    correlationId,
                    Instant.now()
            ));

            var sanitizedRequest = ServerRequest.from(request)
                    .headers(headers -> {
                        ZeroTrustClaims.UNTRUSTED_IDENTITY_HEADERS.forEach(headers::remove);
                        headers.setBearerAuth(issued.tokenValue());
                        headers.set(ZeroTrustClaims.HEADER_CORRELATION_ID, correlationId);
                    })
                    .build();

            var response = next.handle(sanitizedRequest);
            response.headers().set(ZeroTrustClaims.HEADER_CORRELATION_ID, correlationId);
            return response;
        };
    }

    private Set<String> downscope(String scopeClaim, Set<String> allowedScopes) {
        return Arrays.stream(scopeClaim.split("\\s+"))
                .filter(allowedScopes::contains)
                .collect(Collectors.toUnmodifiableSet());
    }

    private String resolveCorrelationId(ServerRequest request) {
        var incoming = request.headers().firstHeader(ZeroTrustClaims.HEADER_CORRELATION_ID);
        return (incoming != null && !incoming.isBlank())
                ? incoming
                : UUID.randomUUID().toString();
    }

}
