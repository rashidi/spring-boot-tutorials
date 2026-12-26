package zin.rashidi.boot.messaging.kafkaretryabletopics;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.kafka.KafkaContainer;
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
    @ServiceConnection
    KafkaContainer kafkaContainer() {
        return new KafkaContainer(DockerImageName.parse("apache/kafka-native:latest"));
    }

    @Bean(destroyMethod = "stop")
    StubSettlementGateway stubSettlementGateway() {
        return new StubSettlementGateway();
    }

    @Bean
    DynamicPropertyRegistrar settlementGatewayProperties(StubSettlementGateway stubSettlementGateway) {
        return registry -> registry.add("app.settlement.gateway-uri", stubSettlementGateway::baseUrl);
    }

}
