package zin.rashidi.boot.security.zerotrustjwt.gateway;

import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;
import zin.rashidi.boot.security.zerotrustjwt.trust.InternalTargetResolver;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustClaims;

import static org.springframework.cloud.gateway.server.mvc.filter.AfterFilterFunctions.addResponseHeader;
import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.prefixPath;
import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.stripPrefix;
import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.cloud.gateway.server.mvc.predicate.GatewayRequestPredicates.path;

@Configuration(proxyBeanMethods = false)
class GatewayRoutesConfiguration {

    @Bean
    RouterFunction<ServerResponse> ledgerRoute(
            GatewayProperties properties,
            InternalTargetResolver targetResolver,
            ZeroTrustTokenExchangeFilter tokenExchangeFilter
    ) {
        return route("ledger-route")
                .route(path("/api/ledger/**"), http())
                .before(stripPrefix(2))
                .before(prefixPath("/internal/ledger"))
                .before(request -> uri(targetResolver.resolve(properties.ledgerServiceUri())).apply(request))
                .filter(tokenExchangeFilter.exchangeFor(
                        ZeroTrustClaims.AUDIENCE_LEDGER,
                        Set.of(ZeroTrustClaims.SCOPE_ACCOUNTS_READ, ZeroTrustClaims.SCOPE_ACCOUNTS_WRITE)
                ))
                .after(addResponseHeader(ZeroTrustClaims.HEADER_GATEWAY_ROUTE, "ledger-route"))
                .build();
    }

    @Bean
    RouterFunction<ServerResponse> auditRoute(
            GatewayProperties properties,
            InternalTargetResolver targetResolver,
            ZeroTrustTokenExchangeFilter tokenExchangeFilter
    ) {
        return route("audit-route")
                .route(path("/api/audit/**"), http())
                .before(stripPrefix(2))
                .before(prefixPath("/internal/audit"))
                .before(request -> uri(targetResolver.resolve(properties.auditServiceUri())).apply(request))
                .filter(tokenExchangeFilter.exchangeFor(
                        ZeroTrustClaims.AUDIENCE_AUDIT,
                        Set.of(ZeroTrustClaims.SCOPE_AUDIT_READ)
                ))
                .after(addResponseHeader(ZeroTrustClaims.HEADER_GATEWAY_ROUTE, "audit-route"))
                .build();
    }

}
