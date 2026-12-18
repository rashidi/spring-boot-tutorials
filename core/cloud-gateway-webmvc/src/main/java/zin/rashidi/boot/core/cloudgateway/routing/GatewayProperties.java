package zin.rashidi.boot.core.cloudgateway.routing;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

@ConfigurationProperties(prefix = "app.gateway")
record GatewayProperties(
        String catalogUri,
        String ordersUri,
        String inventoryUri,
        Duration cacheTtl,
        DataSize cacheMaxSize
) {
}
