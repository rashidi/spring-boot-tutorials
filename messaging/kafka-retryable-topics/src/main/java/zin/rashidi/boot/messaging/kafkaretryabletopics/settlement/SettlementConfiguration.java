package zin.rashidi.boot.messaging.kafkaretryabletopics.settlement;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SettlementProperties.class)
class SettlementConfiguration {

    @Bean
    RestClient settlementRestClient(RestClient.Builder builder, SettlementProperties properties) {
        return builder.baseUrl(properties.gatewayUri()).build();
    }

}
