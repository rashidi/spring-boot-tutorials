package zin.rashidi.boot.messaging.kafkaretryabletopics.settlement;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.settlement")
record SettlementProperties(String gatewayUri) {
}
