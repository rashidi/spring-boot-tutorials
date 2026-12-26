package zin.rashidi.boot.messaging.kafkaretryabletopics;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.client.RestTestClient;
import zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter.DeadLetterStatus;
import zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter.DeadLetterSummary;
import zin.rashidi.boot.messaging.kafkaretryabletopics.payment.PaymentRecord;
import zin.rashidi.boot.messaging.kafkaretryabletopics.payment.PaymentRequest;
import zin.rashidi.boot.messaging.kafkaretryabletopics.payment.PaymentStatus;
import zin.rashidi.boot.messaging.kafkaretryabletopics.payment.PaymentTopics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = RANDOM_PORT)
@DisplayName("Given a payment processing pipeline with Kafka non-blocking retry topics and PostgreSQL")
class KafkaRetryableTopicsIntegrationTests {

    private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(15);

    @Autowired
    private RestTestClient restClient;

    @Autowired
    private StubSettlementGateway settlementGateway;

    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void setUp() {
        settlementGateway.reset();
        jdbcClient.sql("TRUNCATE TABLE dead_letter_entries, payments RESTART IDENTITY CASCADE").update();
    }

    @Nested
    @DisplayName("Given a healthy settlement gateway")
    class HealthySettlement {

        @Test
        @DisplayName("When a valid payment is submitted, Then it settles on the first attempt with no dead-letter entries")
        void settlesOnFirstAttempt() {
            var submitted = submitPayment(new PaymentRequest("PAY-OK-1", new BigDecimal("149.50"), "MYR"));

            assertThat(submitted.status()).isEqualTo(PaymentStatus.PENDING);

            await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
                var payment = fetchPayment(submitted.id());
                assertThat(payment.status()).isEqualTo(PaymentStatus.SETTLED);
                assertThat(payment.attempts()).isEqualTo(1);
                assertThat(payment.failureReason()).isNull();
            });

            assertThat(fetchDeadLetters()).isEmpty();
        }

    }

    @Nested
    @DisplayName("Given transient settlement gateway failures")
    class NonBlockingTransientRetries {

        @Test
        @DisplayName("When the gateway returns 503 twice before recovering, Then non-blocking retry topics settle the payment on attempt 3")
        void recoversViaNonBlockingRetryTopics() {
            settlementGateway.failTimesThenSucceed("PAY-RETRY-1", 2, 503, "Downstream timeout");

            var submitted = submitPayment(new PaymentRequest("PAY-RETRY-1", new BigDecimal("250.00"), "USD"));

            await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
                var payment = fetchPayment(submitted.id());
                assertThat(payment.status()).isEqualTo(PaymentStatus.SETTLED);
                assertThat(payment.attempts()).isEqualTo(3);
                assertThat(payment.failureReason()).isNull();
            });

            assertThat(fetchDeadLetters()).isEmpty();
        }

        @Test
        @DisplayName("When a failing payment and a healthy payment are submitted together, Then the healthy payment settles without blocking behind retries")
        void doesNotBlockHealthyPaymentsDuringRetryBackoff() {
            settlementGateway.failTimesThenSucceed("PAY-SLOW-1", 2, 503, "Temporary gateway overload");

            var failingPayment = submitPayment(new PaymentRequest("PAY-SLOW-1", new BigDecimal("88.00"), "EUR"));
            var healthyPayment = submitPayment(new PaymentRequest("PAY-FAST-1", new BigDecimal("42.00"), "EUR"));

            await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
                var fast = fetchPayment(healthyPayment.id());
                assertThat(fast.status()).isEqualTo(PaymentStatus.SETTLED);
                assertThat(fast.attempts()).isEqualTo(1);
            });

            await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
                var slow = fetchPayment(failingPayment.id());
                assertThat(slow.status()).isEqualTo(PaymentStatus.SETTLED);
                assertThat(slow.attempts()).isEqualTo(3);
            });
        }

    }

    @Nested
    @DisplayName("Given a permanent payment rejection")
    class PermanentFailureBypass {

        @Test
        @DisplayName("When the gateway rejects a payment with 422, Then retries are skipped and the message is routed straight to the dead-letter topic")
        void routesPermanentFailureDirectlyToDltWithoutRetries() {
            settlementGateway.alwaysFail("PAY-PERM-1", 422, "Unsupported currency XXX");

            var submitted = submitPayment(new PaymentRequest("PAY-PERM-1", new BigDecimal("99.99"), "XXX"));

            await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
                var payment = fetchPayment(submitted.id());
                assertThat(payment.status()).isEqualTo(PaymentStatus.DEAD_LETTERED);
                assertThat(payment.attempts()).isEqualTo(1);
                assertThat(payment.failureReason()).contains("Unsupported currency XXX");

                var deadLetters = fetchDeadLetters();
                assertThat(deadLetters).hasSize(1);
                var entry = deadLetters.getFirst();
                assertThat(entry.paymentId()).isEqualTo(submitted.id());
                assertThat(entry.reference()).isEqualTo("PAY-PERM-1");
                assertThat(entry.originalTopic()).isEqualTo(PaymentTopics.PAYMENT_REQUESTS);
                assertThat(entry.exceptionType()).endsWith("PermanentPaymentException");
                assertThat(entry.errorMessage()).contains("Unsupported currency XXX");
                assertThat(entry.status()).isEqualTo(DeadLetterStatus.OPEN);
                assertThat(entry.replayedAt()).isNull();
            });
        }

    }

    @Nested
    @DisplayName("Given exhausted transient retries and dead-letter replay")
    class ExhaustedRetriesAndReplay {

        @Test
        @DisplayName("When all retry attempts fail and the operator replays after recovery, Then the payment settles and duplicate replays return 409 Conflict")
        void exhaustsRetriesCapturesDeadLetterAndReplaysSuccessfully() {
            settlementGateway.alwaysFail("PAY-DLT-1", 503, "Gateway maintenance window");

            var submitted = submitPayment(new PaymentRequest("PAY-DLT-1", new BigDecimal("500.00"), "USD"));

            await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
                var payment = fetchPayment(submitted.id());
                assertThat(payment.status()).isEqualTo(PaymentStatus.DEAD_LETTERED);
                assertThat(payment.attempts()).isEqualTo(3);

                var deadLetters = fetchDeadLetters();
                assertThat(deadLetters).hasSize(1);
                assertThat(deadLetters.getFirst().exceptionType()).endsWith("TransientSettlementException");
                assertThat(deadLetters.getFirst().status()).isEqualTo(DeadLetterStatus.OPEN);
            });

            var deadLetterId = fetchDeadLetters().getFirst().id();
            settlementGateway.succeed("PAY-DLT-1");

            var replayed = restClient.post()
                    .uri("/api/dead-letters/{id}/replay", deadLetterId)
                    .exchange()
                    .expectStatus().isAccepted()
                    .expectBody(DeadLetterSummary.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(replayed).isNotNull();
            assertThat(replayed.status()).isEqualTo(DeadLetterStatus.REPLAYED);
            assertThat(replayed.replayedAt()).isNotNull();

            await().atMost(ASYNC_TIMEOUT).untilAsserted(() -> {
                var payment = fetchPayment(submitted.id());
                assertThat(payment.status()).isEqualTo(PaymentStatus.SETTLED);
                assertThat(payment.attempts()).isEqualTo(4);
                assertThat(payment.failureReason()).isNull();
            });

            restClient.post()
                    .uri("/api/dead-letters/{id}/replay", deadLetterId)
                    .exchange()
                    .expectStatus().isEqualTo(409)
                    .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Dead Letter Entry Already Replayed")
                    .jsonPath("$.detail").isEqualTo("Dead letter entry has already been replayed: " + deadLetterId);
        }

    }

    @Nested
    @DisplayName("Given invalid inputs or missing resources")
    class ErrorHandling {

        @Test
        @DisplayName("When POST /api/payments has an invalid payload, Then 400 Bad Request ProblemDetail is returned")
        void rejectsInvalidPaymentRequest() {
            restClient.post()
                    .uri("/api/payments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new PaymentRequest("", new BigDecimal("-5.00"), ""))
                    .exchange()
                    .expectStatus().isBadRequest()
                    .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        @DisplayName("When GET /api/payments/{id} targets a missing payment, Then 404 Not Found ProblemDetail is returned")
        void returnsNotFoundForMissingPayment() {
            restClient.get()
                    .uri("/api/payments/{id}", 999L)
                    .exchange()
                    .expectStatus().isNotFound()
                    .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Payment Not Found")
                    .jsonPath("$.detail").isEqualTo("Payment not found: 999");
        }

        @Test
        @DisplayName("When POST /api/dead-letters/{id}/replay targets a missing entry, Then 404 Not Found ProblemDetail is returned")
        void returnsNotFoundForMissingDeadLetterEntry() {
            restClient.post()
                    .uri("/api/dead-letters/{id}/replay", 999L)
                    .exchange()
                    .expectStatus().isNotFound()
                    .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Dead Letter Entry Not Found")
                    .jsonPath("$.detail").isEqualTo("Dead letter entry not found: 999");
        }

    }

    private PaymentRecord submitPayment(PaymentRequest request) {
        var record = restClient.post()
                .uri("/api/payments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .expectStatus().isAccepted()
                .expectBody(PaymentRecord.class)
                .returnResult()
                .getResponseBody();
        assertThat(record).isNotNull();
        return record;
    }

    private PaymentRecord fetchPayment(Long id) {
        var record = restClient.get()
                .uri("/api/payments/{id}", id)
                .exchange()
                .expectStatus().isOk()
                .expectBody(PaymentRecord.class)
                .returnResult()
                .getResponseBody();
        assertThat(record).isNotNull();
        return record;
    }

    private List<DeadLetterSummary> fetchDeadLetters() {
        var entries = restClient.get()
                .uri("/api/dead-letters")
                .exchange()
                .expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<List<DeadLetterSummary>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(entries).isNotNull();
        return entries;
    }

}
