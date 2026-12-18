package zin.rashidi.boot.core.cloudgateway;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import zin.rashidi.boot.core.cloudgateway.audit.FallbackIncidentRecord;
import zin.rashidi.boot.core.cloudgateway.routing.GatewayHeaders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = RANDOM_PORT)
@DisplayName("Given a Spring Cloud Gateway Server Web MVC running on virtual threads with WireMock and PostgreSQL")
class CloudGatewayWebMvcIntegrationTests {

    @Autowired
    private RestTestClient restClient;

    @Autowired
    private GenericContainer<?> wireMockContainer;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    private RestClient wireMockAdmin;

    @BeforeEach
    void setUp() {
        var wireMockBaseUrl = "http://" + wireMockContainer.getHost() + ":" + wireMockContainer.getMappedPort(8080);
        this.wireMockAdmin = RestClient.builder().baseUrl(wireMockBaseUrl).build();
        this.wireMockAdmin.post().uri("/__admin/reset").retrieve().toBodilessEntity();
        jdbcClient.sql("TRUNCATE TABLE gateway_fallback_events RESTART IDENTITY").update();
        circuitBreakerRegistry.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }

    @Nested
    @DisplayName("Given functional gateway routes with prefix stripping and correlation ID propagation")
    class RoutingAndCorrelation {

        @Test
        @DisplayName("When GET /api/catalog/products/1 is called with X-Correlation-Id, Then prefix is stripped and the header is propagated end-to-end")
        void propagatesProvidedCorrelationIdAndStripsPrefix() {
            stubJson("GET", "/products/1", 200, """
                    {"id":1,"name":"Spring Boot in Action"}
                    """, Map.of("Cache-Control", "no-store"));

            restClient.get()
                    .uri("/api/catalog/products/1")
                    .header(GatewayHeaders.CORRELATION_ID, "corr-12345")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().valueEquals(GatewayHeaders.CORRELATION_ID, "corr-12345")
                    .expectHeader().valueEquals(GatewayHeaders.GATEWAY_ROUTE, "catalog-route")
                    .expectBody()
                    .jsonPath("$.id").isEqualTo(1)
                    .jsonPath("$.name").isEqualTo("Spring Boot in Action");

            assertThat(countWireMockRequests("GET", "/products/1", Map.of(
                    GatewayHeaders.CORRELATION_ID, Map.of("equalTo", "corr-12345")
            ))).isEqualTo(1);
        }

        @Test
        @DisplayName("When GET /api/catalog/products/2 is called without X-Correlation-Id, Then the gateway generates a UUID correlation header")
        void generatesCorrelationIdWhenMissing() {
            stubJson("GET", "/products/2", 200, """
                    {"id":2,"name":"Spring Cloud Gateway Guide"}
                    """, Map.of("Cache-Control", "no-store"));

            var result = restClient.get()
                    .uri("/api/catalog/products/2")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().valueEquals(GatewayHeaders.GATEWAY_ROUTE, "catalog-route")
                    .returnResult(String.class);

            var correlationId = result.getResponseHeaders().getFirst(GatewayHeaders.CORRELATION_ID);
            assertThat(correlationId).isNotBlank();
            assertThat(UUID.fromString(correlationId)).isNotNull();
        }

        @Test
        @DisplayName("When GET /api/catalog/products/3 is called with a blank X-Correlation-Id, Then the gateway replaces it with a generated UUID")
        void generatesCorrelationIdWhenBlank() {
            stubJson("GET", "/products/3", 200, """
                    {"id":3,"name":"Java 25 Virtual Threads"}
                    """, Map.of("Cache-Control", "no-store"));

            var result = restClient.get()
                    .uri("/api/catalog/products/3")
                    .header(GatewayHeaders.CORRELATION_ID, "   ")
                    .exchange()
                    .expectStatus().isOk()
                    .returnResult(String.class);

            var correlationId = result.getResponseHeaders().getFirst(GatewayHeaders.CORRELATION_ID);
            assertThat(correlationId).isNotBlank();
            assertThat(UUID.fromString(correlationId)).isNotNull();
        }

        @Test
        @DisplayName("When GET /actuator/mappings is requested, Then all three functional gateway routes are exposed")
        void exposesFunctionalRoutesInActuator() {
            restClient.get()
                    .uri("/actuator/mappings")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(String.class)
                    .value(body -> {
                        assertThat(body).contains("/api/catalog/**");
                        assertThat(body).contains("/api/orders/**");
                        assertThat(body).contains("/api/inventory/**");
                    });
        }

    }

    @Nested
    @DisplayName("Given route-level Caffeine LocalResponseCache on the catalog route")
    class LocalResponseCaching {

        @Test
        @DisplayName("When GET /api/catalog/featured returns a public cacheable response, Then repeated requests hit the local cache and Cache-Control no-cache bypasses it")
        void cachesPublicResponsesAndRespectsNoCacheRevalidation() {
            stubJson("GET", "/featured", 200, """
                    {"sku":"BOOK-01","title":"Cloud Native Spring"}
                    """, Map.of("Cache-Control", "public, max-age=60"));

            restClient.get()
                    .uri("/api/catalog/featured")
                    .header(GatewayHeaders.CORRELATION_ID, "cache-miss-1")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().valueEquals(GatewayHeaders.CORRELATION_ID, "cache-miss-1")
                    .expectBody()
                    .jsonPath("$.sku").isEqualTo("BOOK-01");

            restClient.get()
                    .uri("/api/catalog/featured")
                    .header(GatewayHeaders.CORRELATION_ID, "cache-hit-2")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().valueEquals(GatewayHeaders.CORRELATION_ID, "cache-hit-2")
                    .expectHeader().value(HttpHeaders.CACHE_CONTROL, value -> assertThat(value).contains("max-age="))
                    .expectBody()
                    .jsonPath("$.sku").isEqualTo("BOOK-01");

            assertThat(countWireMockRequests("GET", "/featured", Map.of())).isEqualTo(1);

            restClient.get()
                    .uri("/api/catalog/featured")
                    .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.sku").isEqualTo("BOOK-01");

            assertThat(countWireMockRequests("GET", "/featured", Map.of())).isEqualTo(2);
        }

        @Test
        @DisplayName("When GET /api/catalog/private-deals returns Cache-Control private and no-store, Then the gateway never caches the response")
        void skipsCachingPrivateNoStoreResponses() {
            stubJson("GET", "/private-deals", 200, """
                    {"sku":"VIP-99","discount":30}
                    """, Map.of("Cache-Control", "private, no-store"));

            restClient.get()
                    .uri("/api/catalog/private-deals")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.sku").isEqualTo("VIP-99");

            restClient.get()
                    .uri("/api/catalog/private-deals")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.sku").isEqualTo("VIP-99");

            assertThat(countWireMockRequests("GET", "/private-deals", Map.of())).isEqualTo(2);
        }

    }

    @Nested
    @DisplayName("Given Framework Core Retry on the orders route")
    class FrameworkCoreRetry {

        @Test
        @DisplayName("When GET /api/orders/1001 fails twice with 503 before succeeding, Then the gateway retries transparently and returns 200 OK")
        void retriesIdempotentGetOnTransientServerErrors() {
            stubScenario("orders-retry", "Started", "Attempt-2", "GET", "/1001", 503, """
                    {"error":"temporarily unavailable"}
                    """);
            stubScenario("orders-retry", "Attempt-2", "Attempt-3", "GET", "/1001", 503, """
                    {"error":"still recovering"}
                    """);
            stubScenario("orders-retry", "Attempt-3", "Attempt-3", "GET", "/1001", 200, """
                    {"orderId":1001,"status":"CONFIRMED"}
                    """);

            restClient.get()
                    .uri("/api/orders/1001")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().valueEquals(GatewayHeaders.GATEWAY_ROUTE, "orders-route")
                    .expectBody()
                    .jsonPath("$.orderId").isEqualTo(1001)
                    .jsonPath("$.status").isEqualTo("CONFIRMED");

            assertThat(countWireMockRequests("GET", "/1001", Map.of())).isEqualTo(3);
        }

        @Test
        @DisplayName("When POST /api/orders receives 503 Service Unavailable, Then the gateway does not retry non-idempotent POST requests")
        void doesNotRetryNonIdempotentPost() {
            stubJson("POST", "/create", 503, """
                    {"error":"downstream overloaded"}
                    """, Map.of());

            restClient.post()
                    .uri("/api/orders/create")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("""
                            {"sku":"BOOK-01","quantity":2}
                            """)
                    .exchange()
                    .expectStatus().isEqualTo(503);

            assertThat(countWireMockRequests("POST", "/create", Map.of())).isEqualTo(1);
        }

    }

    @Nested
    @DisplayName("Given Resilience4j CircuitBreaker and PostgreSQL fallback auditing on the inventory route")
    class CircuitBreakerAndFallbackAudit {

        @Test
        @DisplayName("When GET /api/inventory/items/SKU-1 succeeds, Then the closed circuit breaker returns the upstream payload")
        void forwardsHealthyInventoryRequest() {
            stubJson("GET", "/items/SKU-1", 200, """
                    {"sku":"SKU-1","available":42}
                    """, Map.of());

            restClient.get()
                    .uri("/api/inventory/items/SKU-1")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().valueEquals(GatewayHeaders.GATEWAY_ROUTE, "inventory-route")
                    .expectBody()
                    .jsonPath("$.sku").isEqualTo("SKU-1")
                    .jsonPath("$.available").isEqualTo(42);
        }

        @Test
        @DisplayName("When GET /api/inventory/items/SKU-DOWN fails four times with 503, Then the circuit opens, short-circuits subsequent calls to RFC 9457 fallback, and audits incidents in PostgreSQL")
        void opensCircuitBreakerShortCircuitsAndAuditsFallbacks() {
            stubJson("GET", "/items/SKU-DOWN", 503, """
                    {"error":"inventory offline"}
                    """, Map.of());

            for (int attempt = 1; attempt <= 4; attempt++) {
                restClient.get()
                        .uri("/api/inventory/items/SKU-DOWN")
                        .header(GatewayHeaders.CORRELATION_ID, "inv-fail-" + attempt)
                        .exchange()
                        .expectStatus().isEqualTo(503)
                        .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .expectBody()
                        .jsonPath("$.type").isEqualTo("https://rashidi.zin.my/problems/upstream-unavailable")
                        .jsonPath("$.title").isEqualTo("Upstream Service Unavailable")
                        .jsonPath("$.service").isEqualTo("inventory")
                        .jsonPath("$.correlationId").isEqualTo("inv-fail-" + attempt);
            }

            assertThat(countWireMockRequests("GET", "/items/SKU-DOWN", Map.of())).isEqualTo(4);
            assertThat(circuitBreakerRegistry.circuitBreaker("inventoryCircuitBreaker").getState())
                    .isEqualTo(CircuitBreaker.State.OPEN);

            // Fifth call must short-circuit directly to fallback without contacting WireMock
            restClient.get()
                    .uri("/api/inventory/items/SKU-DOWN")
                    .header(GatewayHeaders.CORRELATION_ID, "inv-short-circuit")
                    .exchange()
                    .expectStatus().isEqualTo(503)
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.service").isEqualTo("inventory")
                    .jsonPath("$.correlationId").isEqualTo("inv-short-circuit")
                    .jsonPath("$.reason").isEqualTo("CallNotPermittedException");

            assertThat(countWireMockRequests("GET", "/items/SKU-DOWN", Map.of())).isEqualTo(4);

            var allIncidents = restClient.get()
                    .uri("/api/gateway/fallbacks")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<FallbackIncidentRecord>>() {})
                    .returnResult()
                    .getResponseBody();

            assertThat(allIncidents).hasSize(5);
            assertThat(allIncidents.getLast().service()).isEqualTo("inventory");
            assertThat(allIncidents.getLast().originalPath()).isEqualTo("/api/inventory/items/SKU-DOWN");
            assertThat(allIncidents.getLast().correlationId()).isEqualTo("inv-short-circuit");
            assertThat(allIncidents.getLast().reason()).isEqualTo("CallNotPermittedException");
            assertThat(allIncidents.getLast().occurredAt()).isNotNull();

            var filteredIncidents = restClient.get()
                    .uri("/api/gateway/fallbacks?service=inventory")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<FallbackIncidentRecord>>() {})
                    .returnResult()
                    .getResponseBody();

            assertThat(filteredIncidents).hasSize(5);

            var blankFilterIncidents = restClient.get()
                    .uri("/api/gateway/fallbacks?service=   ")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<FallbackIncidentRecord>>() {})
                    .returnResult()
                    .getResponseBody();

            assertThat(blankFilterIncidents).hasSize(5);
        }

        @Test
        @DisplayName("When /internal/fallback/direct is invoked directly without forward or correlation metadata, Then default fallback metadata is returned and audited")
        void handlesDirectFallbackWithoutCircuitBreakerMetadata() {
            restClient.get()
                    .uri("/internal/fallback/direct")
                    .exchange()
                    .expectStatus().isEqualTo(503)
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.service").isEqualTo("direct")
                    .jsonPath("$.correlationId").isEqualTo("unknown")
                    .jsonPath("$.reason").isEqualTo("Upstream service unavailable");

            restClient.get()
                    .uri("/internal/fallback/direct")
                    .header(GatewayHeaders.CORRELATION_ID, "   ")
                    .exchange()
                    .expectStatus().isEqualTo(503)
                    .expectBody()
                    .jsonPath("$.correlationId").isEqualTo("unknown");

            var directIncidents = restClient.get()
                    .uri("/api/gateway/fallbacks?service=direct")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<FallbackIncidentRecord>>() {})
                    .returnResult()
                    .getResponseBody();

            assertThat(directIncidents).hasSize(2);
            assertThat(directIncidents.getFirst().originalPath()).isEqualTo("/internal/fallback/direct");
            assertThat(directIncidents.getFirst().reason()).isEqualTo("Upstream service unavailable");
        }

    }

    private void stubJson(String method, String urlPath, int status, String body, Map<String, String> extraHeaders) {
        var headers = new java.util.LinkedHashMap<String, String>();
        headers.put("Content-Type", MediaType.APPLICATION_JSON_VALUE);
        headers.putAll(extraHeaders);

        wireMockAdmin.post()
                .uri("/__admin/mappings")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "request", Map.of("method", method, "urlPath", urlPath),
                        "response", Map.of("status", status, "headers", headers, "body", body)
                ))
                .retrieve()
                .toBodilessEntity();
    }

    private void stubScenario(
            String scenarioName,
            String requiredState,
            String newState,
            String method,
            String urlPath,
            int status,
            String body
    ) {
        wireMockAdmin.post()
                .uri("/__admin/mappings")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "scenarioName", scenarioName,
                        "requiredScenarioState", requiredState,
                        "newScenarioState", newState,
                        "request", Map.of("method", method, "urlPath", urlPath),
                        "response", Map.of(
                                "status", status,
                                "headers", Map.of("Content-Type", MediaType.APPLICATION_JSON_VALUE),
                                "body", body
                        )
                ))
                .retrieve()
                .toBodilessEntity();
    }

    private int countWireMockRequests(String method, String urlPath, Map<String, Object> headers) {
        var requestPattern = new java.util.LinkedHashMap<String, Object>();
        requestPattern.put("method", method);
        requestPattern.put("urlPath", urlPath);
        if (!headers.isEmpty()) {
            requestPattern.put("headers", headers);
        }

        var response = wireMockAdmin.post()
                .uri("/__admin/requests/count")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestPattern)
                .retrieve()
                .body(WireMockCountResponse.class);

        assertThat(response).isNotNull();
        return response.count();
    }

    private record WireMockCountResponse(int count) {
    }

}
