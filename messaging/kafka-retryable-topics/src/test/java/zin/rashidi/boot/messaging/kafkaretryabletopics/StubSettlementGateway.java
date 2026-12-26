package zin.rashidi.boot.messaging.kafkaretryabletopics;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.json.JsonMapper;
import zin.rashidi.boot.messaging.kafkaretryabletopics.payment.PaymentMessage;

public class StubSettlementGateway {

    private record StubResponse(int statusCode, String body) {
    }

    private final HttpServer server;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final Map<String, Queue<StubResponse>> plannedResponses = new ConcurrentHashMap<>();
    private final Map<String, StubResponse> defaultResponses = new ConcurrentHashMap<>();

    public StubSettlementGateway() {
        try {
            this.server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to start stub settlement gateway", ex);
        }
        this.server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        this.server.createContext("/settlements", this::handleSettlement);
        this.server.start();
    }

    public String baseUrl() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    public void reset() {
        plannedResponses.clear();
        defaultResponses.clear();
    }

    public void failTimesThenSucceed(String reference, int failures, int statusCode, String body) {
        var queue = new ConcurrentLinkedQueue<StubResponse>();
        for (int i = 0; i < failures; i++) {
            queue.add(new StubResponse(statusCode, body));
        }
        plannedResponses.put(reference, queue);
        defaultResponses.put(reference, new StubResponse(200, "SETTLED"));
    }

    public void alwaysFail(String reference, int statusCode, String body) {
        plannedResponses.remove(reference);
        defaultResponses.put(reference, new StubResponse(statusCode, body));
    }

    public void succeed(String reference) {
        plannedResponses.remove(reference);
        defaultResponses.put(reference, new StubResponse(200, "SETTLED"));
    }

    public void stop() {
        server.stop(0);
    }

    private void handleSettlement(HttpExchange exchange) throws IOException {
        try (exchange) {
            var payload = jsonMapper.readValue(exchange.getRequestBody(), PaymentMessage.class);
            var response = nextResponse(payload.reference());
            var bytes = response.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
            exchange.sendResponseHeaders(response.statusCode(), bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    private StubResponse nextResponse(String reference) {
        var queue = plannedResponses.get(reference);
        if (queue != null) {
            var planned = queue.poll();
            if (planned != null) {
                return planned;
            }
        }
        return defaultResponses.getOrDefault(reference, new StubResponse(200, "SETTLED"));
    }

}
