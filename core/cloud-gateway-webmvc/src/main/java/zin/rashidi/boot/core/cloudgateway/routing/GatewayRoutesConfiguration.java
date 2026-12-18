package zin.rashidi.boot.core.cloudgateway.routing;

import java.time.Duration;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import static org.springframework.cloud.gateway.server.mvc.filter.AfterFilterFunctions.addResponseHeader;
import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.stripPrefix;
import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.filter.CircuitBreakerFilterFunctions.circuitBreaker;
import static org.springframework.cloud.gateway.server.mvc.filter.ResponseCacheFilterFunctions.localResponseCache;
import static org.springframework.cloud.gateway.server.mvc.filter.RetryFilterFunctions.retry;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.cloud.gateway.server.mvc.predicate.GatewayRequestPredicates.path;

@Configuration(proxyBeanMethods = false)
class GatewayRoutesConfiguration {

    @Bean
    RouterFunction<ServerResponse> catalogRoute(
            GatewayProperties properties,
            CorrelationIdFilter correlationIdFilter
    ) {
        return route("catalog-route")
                .route(path("/api/catalog/**"), http())
                .before(stripPrefix(2))
                .before(uri(properties.catalogUri()))
                .filter(correlationIdFilter)
                .filter(localResponseCache(properties.cacheTtl(), properties.cacheMaxSize()))
                .after(addResponseHeader(GatewayHeaders.GATEWAY_ROUTE, "catalog-route"))
                .build();
    }

    @Bean
    RouterFunction<ServerResponse> ordersRoute(
            GatewayProperties properties,
            CorrelationIdFilter correlationIdFilter
    ) {
        return route("orders-route")
                .route(path("/api/orders/**"), http())
                .before(stripPrefix(2))
                .before(uri(properties.ordersUri()))
                .filter(correlationIdFilter)
                .filter(retry(config -> config
                        .setRetries(2)
                        .setSeries(Set.of(HttpStatus.Series.SERVER_ERROR))
                        .setMethods(Set.of(HttpMethod.GET))
                        .setBackoff(Duration.ofMillis(25), Duration.ofMillis(100), 2)))
                .after(addResponseHeader(GatewayHeaders.GATEWAY_ROUTE, "orders-route"))
                .build();
    }

    @Bean
    RouterFunction<ServerResponse> inventoryRoute(
            GatewayProperties properties,
            CorrelationIdFilter correlationIdFilter
    ) {
        return route("inventory-route")
                .route(path("/api/inventory/**"), http())
                .before(stripPrefix(2))
                .before(uri(properties.inventoryUri()))
                .filter(correlationIdFilter)
                .filter(circuitBreaker(config -> config
                        .setId("inventoryCircuitBreaker")
                        .setFallbackUri("forward:/internal/fallback/inventory")
                        .setStatusCodes("502", "503", "504")))
                .after(addResponseHeader(GatewayHeaders.GATEWAY_ROUTE, "inventory-route"))
                .build();
    }

}
