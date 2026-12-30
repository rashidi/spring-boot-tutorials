package zin.rashidi.boot.security.zerotrustjwt.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.gateway")
record GatewayProperties(
        String ledgerServiceUri,
        String auditServiceUri
) {
}
