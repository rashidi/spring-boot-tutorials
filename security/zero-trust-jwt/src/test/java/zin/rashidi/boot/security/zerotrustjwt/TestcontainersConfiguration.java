package zin.rashidi.boot.security.zerotrustjwt;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    ExternalIdentityProvider externalIdentityProvider() {
        return new ExternalIdentityProvider();
    }

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:latest"))
                .withInitScripts("schema.sql");
    }

    @Bean
    GenericContainer<?> externalIdpContainer(ExternalIdentityProvider externalIdentityProvider) {
        var mappingJson = """
                {
                  "request": {
                    "method": "GET",
                    "urlPath": "/.well-known/jwks.json"
                  },
                  "response": {
                    "status": 200,
                    "headers": {
                      "Content-Type": "application/json"
                    },
                    "jsonBody": %s
                  }
                }
                """.formatted(externalIdentityProvider.publicJwksJson());

        return new GenericContainer<>(DockerImageName.parse("wiremock/wiremock:3.9.1"))
                .withExposedPorts(8080)
                .withCopyToContainer(Transferable.of(mappingJson), "/home/wiremock/mappings/jwks.json")
                .waitingFor(Wait.forHttp("/.well-known/jwks.json").forStatusCode(200));
    }

    @Bean
    DynamicPropertyRegistrar externalIdpProperties(GenericContainer<?> externalIdpContainer) {
        return registry -> {
            var baseUrl = "http://" + externalIdpContainer.getHost() + ":" + externalIdpContainer.getMappedPort(8080);
            registry.add("app.zero-trust.external-jwk-set-uri", () -> baseUrl + "/.well-known/jwks.json");
        };
    }

}
