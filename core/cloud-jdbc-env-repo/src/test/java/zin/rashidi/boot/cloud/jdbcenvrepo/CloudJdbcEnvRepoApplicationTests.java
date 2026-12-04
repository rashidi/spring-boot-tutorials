package zin.rashidi.boot.cloud.jdbcenvrepo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

@AutoConfigureRestTestClient
@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SpringBootTest(classes = CloudJdbcEnvRepoApplication.class, webEnvironment = RANDOM_PORT)
@DisplayName("Given a JDBC-backed Config Server, When configuration is requested, Then database properties are served")
class CloudJdbcEnvRepoApplicationTests {

    @Container
    @ServiceConnection
    private static final MySQLContainer MYSQL = new MySQLContainer("mysql:lts")
            .withInitScript("init-script.sql");

    @LocalServerPort
    private int configServerPort;

    @Autowired
    private RestTestClient restClient;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private ConfigurableApplicationContext clientContext;

    private RestTestClient greetClient;

    @BeforeAll
    void startClient() {
        clientContext = new SpringApplicationBuilder(GreetClientConfiguration.class)
                .run(
                        "--server.port=0",
                        "--spring.config.name=greet-client",
                        "--config.server.port=" + configServerPort,
                        "--spring.cloud.config.enabled=true"
                );
        int clientPort = clientContext.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
        greetClient = RestTestClient.bindToServer()
                .baseUrl("http://localhost:" + clientPort)
                .build();
    }

    @AfterAll
    void stopClient() {
        if (clientContext != null) {
            clientContext.close();
        }
    }

    @Test
    @DisplayName("Given app.greet.name is Demo in the database, When the Config Client calls greet, Then it returns Hello, my name is Demo")
    void greet() {
        greetClient.get().uri("/greet?greeting={greeting}", "Hello")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("Hello, my name is Demo");
    }

    @Test
    @DisplayName("Given a greeting containing HTML, When the Config Client calls greet, Then it is returned as plain text")
    void greetReturnsPlainText() {
        greetClient.get().uri("/greet?greeting={greeting}", "<script>alert(1)</script>")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.TEXT_PLAIN)
                .expectBody(String.class).isEqualTo("<script>alert(1)</script>, my name is Demo");
    }

    @Test
    @DisplayName("Given an updated database property, When the Config Client refreshes, Then greet uses the new value")
    void refreshGreeting() {
        String sql = "UPDATE PROPERTIES SET `VALUE` = ? WHERE `KEY` = ? AND APPLICATION = ? AND PROFILE = ? AND LABEL = ?";
        try {
            assertThat(jdbcTemplate.update(sql, "Updated", "app.greet.name", "demo", "default", "main")).isEqualTo(1);
            greetClient.post().uri("/actuator/refresh").exchange().expectStatus().isOk();
            greetClient.get().uri("/greet?greeting={greeting}", "Hello")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(String.class).isEqualTo("Hello, my name is Updated");
        }
        finally {
            jdbcTemplate.update(sql, "Demo", "app.greet.name", "demo", "default", "main");
            greetClient.post().uri("/actuator/refresh").exchange().expectStatus().isOk();
        }
    }

    @Test
    @DisplayName("Given a populated main label, When I request the default configuration, Then the Config Server returns the database property")
    void configServerReturnsConfiguration() {
        restClient.get().uri("/demo/default")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).value(body -> assertThat(body).contains("app.greet.name", "Demo"));
    }

    @Test
    @DisplayName("Given an unknown application, When I request its configuration, Then the Config Server returns not found")
    void configServerRejectsEmptyConfiguration() {
        restClient.get().uri("/unknown/default")
                .exchange()
                .expectStatus().isNotFound();
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
    @ComponentScan("zin.rashidi.boot.cloud.jdbcenvrepo.greet")
    static class GreetClientConfiguration {
    }

}
