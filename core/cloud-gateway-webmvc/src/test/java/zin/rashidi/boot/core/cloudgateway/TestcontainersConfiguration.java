package zin.rashidi.boot.core.cloudgateway;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:latest"))
                .withInitScripts("schema.sql");
    }

    @Bean
    GenericContainer<?> wireMockContainer() {
        return new GenericContainer<>(DockerImageName.parse("wiremock/wiremock:3.9.1"))
                .withExposedPorts(8080)
                .waitingFor(Wait.forHttp("/__admin/mappings").forStatusCode(200));
    }

    @Bean
    DynamicPropertyRegistrar gatewayUpstreamProperties(GenericContainer<?> wireMockContainer) {
        return registry -> {
            var baseUrl = "http://" + wireMockContainer.getHost() + ":" + wireMockContainer.getMappedPort(8080);
            registry.add("app.gateway.catalog-uri", () -> baseUrl);
            registry.add("app.gateway.orders-uri", () -> baseUrl);
            registry.add("app.gateway.inventory-uri", () -> baseUrl);
        };
    }

}
