package zin.rashidi.boot.messaging.kafkaretryabletopics.settlement;

import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import zin.rashidi.boot.messaging.kafkaretryabletopics.payment.PaymentMessage;

@Component
class SettlementGatewayClient {

    private final RestClient settlementRestClient;

    SettlementGatewayClient(RestClient settlementRestClient) {
        this.settlementRestClient = settlementRestClient;
    }

    void settle(PaymentMessage message) {
        settlementRestClient.post()
                .uri("/settlements")
                .contentType(MediaType.APPLICATION_JSON)
                .body(message)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                    var body = new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                    throw new PermanentPaymentException(
                            "Settlement rejected (%d): %s".formatted(response.getStatusCode().value(), body)
                    );
                })
                .onStatus(HttpStatusCode::is5xxServerError, (request, response) -> {
                    var body = new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                    throw new TransientSettlementException(
                            "Settlement gateway unavailable (%d): %s".formatted(response.getStatusCode().value(), body)
                    );
                })
                .toBodilessEntity();
    }

}
