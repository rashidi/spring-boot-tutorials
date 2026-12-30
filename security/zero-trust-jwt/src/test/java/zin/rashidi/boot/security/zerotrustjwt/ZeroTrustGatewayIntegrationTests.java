package zin.rashidi.boot.security.zerotrustjwt;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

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
import zin.rashidi.boot.security.zerotrustjwt.audit.AuditEventRecord;
import zin.rashidi.boot.security.zerotrustjwt.ledger.AccountSnapshot;
import zin.rashidi.boot.security.zerotrustjwt.ledger.TransferRequest;
import zin.rashidi.boot.security.zerotrustjwt.ledger.TransferResult;
import zin.rashidi.boot.security.zerotrustjwt.trust.DelegatedTokenRequest;
import zin.rashidi.boot.security.zerotrustjwt.trust.InternalJwtIssuer;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustClaims;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = RANDOM_PORT)
@DisplayName("Given a Zero Trust API Gateway and internal services secured with asymmetric JWT token exchange")
class ZeroTrustGatewayIntegrationTests {

    @Autowired
    private RestTestClient restClient;

    @Autowired
    private ExternalIdentityProvider externalIdp;

    @Autowired
    private InternalJwtIssuer internalJwtIssuer;

    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void setUp() {
        jdbcClient.sql("TRUNCATE TABLE security_audit_events RESTART IDENTITY").update();
        jdbcClient.sql("TRUNCATE TABLE ledger_accounts RESTART IDENTITY").update();

        jdbcClient.sql("""
                INSERT INTO ledger_accounts (account_number, tenant_id, owner, balance)
                VALUES
                    ('ACC-1001', 'tenant-a', 'alice', 1000.00),
                    ('ACC-1002', 'tenant-a', 'bob', 500.00),
                    ('ACC-2001', 'tenant-b', 'carol', 2500.00)
                """).update();
    }

    @Nested
    @DisplayName("Given an external client authenticating at the edge API gateway")
    class EdgeGatewayAuthentication {

        @Test
        @DisplayName("When GET /api/ledger/accounts/ACC-1001 is called without a bearer token, Then gateway rejects with 401 ProblemDetail")
        void rejectsMissingBearerToken() {
            restClient.get()
                    .uri("/api/ledger/accounts/ACC-1001")
                    .exchange()
                    .expectStatus().isUnauthorized()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Unauthorized")
                    .jsonPath("$.type").isEqualTo("https://rashidi.zin.my/problems/unauthorized");
        }

        @Test
        @DisplayName("When GET /api/ledger/accounts/ACC-1001 is called with a forged, expired, wrong-issuer, wrong-audience, or missing-tenant JWT, Then gateway rejects with 401 Unauthorized")
        void rejectsInvalidExternalTokens() {
            var now = Instant.now();
            var invalidTokens = List.of(
                    externalIdp.issueForgedTokenSignedByRogueKey("alice", "tenant-a", "accounts:read"),
                    externalIdp.issueToken(
                            ExternalIdentityProvider.EXTERNAL_ISSUER,
                            List.of(ZeroTrustClaims.AUDIENCE_GATEWAY),
                            "alice",
                            "tenant-a",
                            "accounts:read",
                            now.minusSeconds(600),
                            now.minusSeconds(300)
                    ),
                    externalIdp.issueToken(
                            "https://untrusted-idp.example.com",
                            List.of(ZeroTrustClaims.AUDIENCE_GATEWAY),
                            "alice",
                            "tenant-a",
                            "accounts:read",
                            now,
                            now.plusSeconds(300)
                    ),
                    externalIdp.issueToken(
                            ExternalIdentityProvider.EXTERNAL_ISSUER,
                            List.of("different-audience"),
                            "alice",
                            "tenant-a",
                            "accounts:read",
                            now,
                            now.plusSeconds(300)
                    ),
                    externalIdp.issueToken(
                            ExternalIdentityProvider.EXTERNAL_ISSUER,
                            List.of(ZeroTrustClaims.AUDIENCE_GATEWAY),
                            "alice",
                            null,
                            "accounts:read",
                            now,
                            now.plusSeconds(300)
                    )
            );

            for (var token : invalidTokens) {
                restClient.get()
                        .uri("/api/ledger/accounts/ACC-1001")
                        .headers(headers -> headers.setBearerAuth(token))
                        .exchange()
                        .expectStatus().isUnauthorized()
                        .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
            }
        }

        @Test
        @DisplayName("When a valid external JWT lacks the required scope for a gateway route, Then gateway rejects with 403 Forbidden")
        void rejectsInsufficientScopeAtGateway() {
            var auditOnlyToken = externalIdp.issueAccessToken("auditor", "tenant-a", ZeroTrustClaims.SCOPE_AUDIT_READ);

            restClient.get()
                    .uri("/api/ledger/accounts/ACC-1001")
                    .headers(headers -> headers.setBearerAuth(auditOnlyToken))
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Access Denied")
                    .jsonPath("$.type").isEqualTo("https://rashidi.zin.my/problems/access-denied");
        }

        @Test
        @DisplayName("When an unmapped endpoint is requested, Then zero-trust default-deny policy rejects with 401 Unauthorized")
        void deniesUnmappedRoutesByDefault() {
            restClient.get()
                    .uri("/unmapped/secret")
                    .exchange()
                    .expectStatus().isUnauthorized()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        @DisplayName("When GET /.well-known/jwks.json is requested, Then only the gateway public RSA key is published")
        void exposesPublicJwksWithoutPrivateMaterial() {
            restClient.get()
                    .uri("/.well-known/jwks.json")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.keys[0].kty").isEqualTo("RSA")
                    .jsonPath("$.keys[0].kid").isEqualTo("gateway-signing-key-1")
                    .jsonPath("$.keys[0].d").doesNotExist();
        }

    }

    @Nested
    @DisplayName("Given an authenticated user routed from the gateway to the internal ledger service")
    class GatewayToInternalTokenExchange {

        @Test
        @DisplayName("When GET /api/ledger/accounts/ACC-1001 is called with broad scopes and spoofed headers, Then gateway strips spoofed headers, downscopes the delegated JWT, and returns verified claims")
        void exchangesTokenStripsSpoofedHeadersAndDownscopes() {
            var broadToken = externalIdp.issueAccessToken(
                    "alice",
                    "tenant-a",
                    "accounts:read accounts:write audit:read"
            );

            var snapshot = restClient.get()
                    .uri("/api/ledger/accounts/ACC-1001")
                    .headers(headers -> {
                        headers.setBearerAuth(broadToken);
                        headers.set(ZeroTrustClaims.HEADER_CORRELATION_ID, "corr-zt-100");
                        headers.set("X-User-Id", "spoofed-admin");
                        headers.set("X-Tenant-Id", "tenant-b");
                        headers.set("X-User-Roles", "ADMIN");
                        headers.set("X-Actor-Id", "evil-proxy");
                    })
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().valueEquals(ZeroTrustClaims.HEADER_GATEWAY_ROUTE, "ledger-route")
                    .expectHeader().valueEquals(ZeroTrustClaims.HEADER_CORRELATION_ID, "corr-zt-100")
                    .expectBody(AccountSnapshot.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(snapshot).isNotNull();
            assertThat(snapshot.accountNumber()).isEqualTo("ACC-1001");
            assertThat(snapshot.tenantId()).isEqualTo("tenant-a");
            assertThat(snapshot.owner()).isEqualTo("alice");
            assertThat(snapshot.balance()).isEqualByComparingTo("1000.00");
            assertThat(snapshot.verifiedSubject()).isEqualTo("alice");
            assertThat(snapshot.verifiedActor()).isEqualTo("edge-gateway");
            assertThat(snapshot.verifiedScopes())
                    .containsExactlyInAnyOrder(ZeroTrustClaims.SCOPE_ACCOUNTS_READ, ZeroTrustClaims.SCOPE_ACCOUNTS_WRITE)
                    .doesNotContain(ZeroTrustClaims.SCOPE_AUDIT_READ);
        }

        @Test
        @DisplayName("When GET /api/ledger/accounts/ACC-1001 is called without or with blank X-Correlation-Id, Then gateway generates a valid UUID correlation header")
        void generatesCorrelationIdWhenMissingOrBlank() {
            var token = externalIdp.issueAccessToken("alice", "tenant-a", ZeroTrustClaims.SCOPE_ACCOUNTS_READ);

            var missingHeaderResult = restClient.get()
                    .uri("/api/ledger/accounts/ACC-1001")
                    .headers(headers -> headers.setBearerAuth(token))
                    .exchange()
                    .expectStatus().isOk()
                    .returnResult(AccountSnapshot.class);

            var generatedId = missingHeaderResult.getResponseHeaders().getFirst(ZeroTrustClaims.HEADER_CORRELATION_ID);
            assertThat(generatedId).isNotBlank();
            assertThat(UUID.fromString(generatedId)).isNotNull();

            var blankHeaderResult = restClient.get()
                    .uri("/api/ledger/accounts/ACC-1001")
                    .headers(headers -> {
                        headers.setBearerAuth(token);
                        headers.set(ZeroTrustClaims.HEADER_CORRELATION_ID, "   ");
                    })
                    .exchange()
                    .expectStatus().isOk()
                    .returnResult(AccountSnapshot.class);

            var replacementId = blankHeaderResult.getResponseHeaders().getFirst(ZeroTrustClaims.HEADER_CORRELATION_ID);
            assertThat(replacementId).isNotBlank();
            assertThat(UUID.fromString(replacementId)).isNotNull();
        }

        @Test
        @DisplayName("When POST /api/ledger/accounts/ACC-1001/transfers executes a valid intra-tenant transfer, Then balances update atomically in PostgreSQL")
        void transfersFundsWithinSameTenant() {
            var token = externalIdp.issueAccessToken(
                    "alice",
                    "tenant-a",
                    "accounts:read accounts:write"
            );

            var result = restClient.post()
                    .uri("/api/ledger/accounts/ACC-1001/transfers")
                    .headers(headers -> {
                        headers.setBearerAuth(token);
                        headers.set(ZeroTrustClaims.HEADER_CORRELATION_ID, "corr-transfer-1");
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new TransferRequest("ACC-1002", new BigDecimal("250.00")))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(TransferResult.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(result).isNotNull();
            assertThat(result.remainingBalance()).isEqualByComparingTo("750.00");
            assertThat(result.verifiedSubject()).isEqualTo("alice");
            assertThat(result.verifiedActor()).isEqualTo("edge-gateway");

            var targetSnapshot = restClient.get()
                    .uri("/api/ledger/accounts/ACC-1002")
                    .headers(headers -> headers.setBearerAuth(token))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(AccountSnapshot.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(targetSnapshot).isNotNull();
            assertThat(targetSnapshot.balance()).isEqualByComparingTo("750.00");
        }

        @Test
        @DisplayName("When ledger receives unknown account, same-account transfer, or overdraft requests, Then RFC 9457 ProblemDetail errors are returned")
        void returnsProblemDetailsForLedgerDomainErrors() {
            var token = externalIdp.issueAccessToken(
                    "alice",
                    "tenant-a",
                    "accounts:read accounts:write"
            );

            restClient.get()
                    .uri("/api/ledger/accounts/ACC-9999")
                    .headers(headers -> headers.setBearerAuth(token))
                    .exchange()
                    .expectStatus().isNotFound()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Account Not Found");

            restClient.post()
                    .uri("/api/ledger/accounts/ACC-1001/transfers")
                    .headers(headers -> headers.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new TransferRequest("ACC-1001", new BigDecimal("50.00")))
                    .exchange()
                    .expectStatus().isBadRequest()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Invalid Transfer");

            restClient.post()
                    .uri("/api/ledger/accounts/ACC-9999/transfers")
                    .headers(headers -> headers.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new TransferRequest("ACC-1002", new BigDecimal("50.00")))
                    .exchange()
                    .expectStatus().isNotFound();

            restClient.post()
                    .uri("/api/ledger/accounts/ACC-1001/transfers")
                    .headers(headers -> headers.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new TransferRequest("ACC-9999", new BigDecimal("50.00")))
                    .exchange()
                    .expectStatus().isNotFound();

            restClient.post()
                    .uri("/api/ledger/accounts/ACC-1001/transfers")
                    .headers(headers -> headers.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new TransferRequest("ACC-1002", new BigDecimal("5000.00")))
                    .exchange()
                    .expectStatus().isEqualTo(409)
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Insufficient Funds");
        }

    }

    @Nested
    @DisplayName("Given direct lateral-movement calls targeting internal services without traversing the gateway")
    class InternalServiceZeroTrustEnforcement {

        @Test
        @DisplayName("When /internal/ledger/accounts/ACC-1001 is called directly with spoofed headers and no JWT, Then internal service rejects with 401 Unauthorized")
        void rejectsDirectCallWithSpoofedHeadersOnly() {
            restClient.get()
                    .uri("/internal/ledger/accounts/ACC-1001")
                    .headers(headers -> {
                        headers.set("X-User-Id", "alice");
                        headers.set("X-Tenant-Id", "tenant-a");
                        headers.set("X-User-Roles", "ADMIN");
                    })
                    .exchange()
                    .expectStatus().isUnauthorized()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        @DisplayName("When an external IdP JWT is replayed directly against /internal/ledger/accounts/ACC-1001, Then internal service rejects with 401 Unauthorized")
        void rejectsExternalJwtReplayedDirectlyToInternalService() {
            var externalToken = externalIdp.issueAccessToken("alice", "tenant-a", "accounts:read accounts:write");

            restClient.get()
                    .uri("/internal/ledger/accounts/ACC-1001")
                    .headers(headers -> headers.setBearerAuth(externalToken))
                    .exchange()
                    .expectStatus().isUnauthorized()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        @DisplayName("When an internal JWT minted for ledger-service is replayed against /internal/audit/events, Then audit service rejects with 401 due to audience mismatch")
        void rejectsCrossServiceAudienceReplay() {
            var ledgerInternalToken = internalJwtIssuer.issue(new DelegatedTokenRequest(
                    "alice",
                    "tenant-a",
                    ZeroTrustClaims.AUDIENCE_LEDGER,
                    Set.of(ZeroTrustClaims.SCOPE_AUDIT_READ),
                    "edge-gateway"
            ));

            restClient.get()
                    .uri("/internal/audit/events")
                    .headers(headers -> headers.setBearerAuth(ledgerInternalToken.tokenValue()))
                    .exchange()
                    .expectStatus().isUnauthorized()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        @DisplayName("When an internal JWT carries an untrusted RFC 8693 actor claim, Then internal ledger service rejects with 401 Unauthorized")
        void rejectsUntrustedActorClaim() {
            var rogueActorToken = internalJwtIssuer.issue(new DelegatedTokenRequest(
                    "alice",
                    "tenant-a",
                    ZeroTrustClaims.AUDIENCE_LEDGER,
                    Set.of(ZeroTrustClaims.SCOPE_ACCOUNTS_READ),
                    "rogue-service"
            ));

            restClient.get()
                    .uri("/internal/ledger/accounts/ACC-1001")
                    .headers(headers -> headers.setBearerAuth(rogueActorToken.tokenValue()))
                    .exchange()
                    .expectStatus().isUnauthorized()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        @DisplayName("When /internal/audit/events is called with a valid audit-service JWT lacking audit:read scope, Then audit service rejects with 403 Forbidden")
        void rejectsAuditServiceCallMissingAuditScope() {
            var unscopedAuditToken = internalJwtIssuer.issue(new DelegatedTokenRequest(
                    "alice",
                    "tenant-a",
                    ZeroTrustClaims.AUDIENCE_AUDIT,
                    Set.of(ZeroTrustClaims.SCOPE_ACCOUNTS_READ),
                    "edge-gateway"
            ));

            restClient.get()
                    .uri("/internal/audit/events")
                    .headers(headers -> headers.setBearerAuth(unscopedAuditToken.tokenValue()))
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

    }

    @Nested
    @DisplayName("Given fine-grained method authorization, tenant isolation, and continuous PostgreSQL security auditing")
    class FineGrainedAuthorizationAndAuditing {

        @Test
        @DisplayName("When read-only or cross-tenant operations are attempted, Then internal ledger rejects with 403 and all security events are queryable through /api/audit/events")
        void enforcesLeastPrivilegeTenantIsolationAndAuditsEvents() {
            var readOnlyToken = externalIdp.issueAccessToken("viewer", "tenant-a", ZeroTrustClaims.SCOPE_ACCOUNTS_READ);
            var tenantAWriterToken = externalIdp.issueAccessToken(
                    "alice",
                    "tenant-a",
                    "accounts:read accounts:write"
            );
            var auditorToken = externalIdp.issueAccessToken("secops", "tenant-a", ZeroTrustClaims.SCOPE_AUDIT_READ);

            // 1. Read-only caller cannot transfer (missing SCOPE_accounts:write)
            restClient.post()
                    .uri("/api/ledger/accounts/ACC-1001/transfers")
                    .headers(headers -> headers.setBearerAuth(readOnlyToken))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new TransferRequest("ACC-1002", new BigDecimal("10.00")))
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);

            // 2. Tenant-A caller cannot read Tenant-B's account (IDOR prevention)
            restClient.get()
                    .uri("/api/ledger/accounts/ACC-2001")
                    .headers(headers -> headers.setBearerAuth(tenantAWriterToken))
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);

            // 3. Tenant-A caller cannot transfer into Tenant-B's account
            restClient.post()
                    .uri("/api/ledger/accounts/ACC-1001/transfers")
                    .headers(headers -> headers.setBearerAuth(tenantAWriterToken))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new TransferRequest("ACC-2001", new BigDecimal("10.00")))
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);

            // 4. Authorized transfer succeeds
            restClient.post()
                    .uri("/api/ledger/accounts/ACC-1001/transfers")
                    .headers(headers -> {
                        headers.setBearerAuth(tenantAWriterToken);
                        headers.set(ZeroTrustClaims.HEADER_CORRELATION_ID, "corr-audit-check");
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new TransferRequest("ACC-1002", new BigDecimal("100.00")))
                    .exchange()
                    .expectStatus().isOk();

            // 5. Auditor queries all audit events through gateway -> audit-service
            var allEvents = restClient.get()
                    .uri("/api/audit/events")
                    .headers(headers -> headers.setBearerAuth(auditorToken))
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().valueEquals(ZeroTrustClaims.HEADER_GATEWAY_ROUTE, "audit-route")
                    .expectBody(new ParameterizedTypeReference<List<AuditEventRecord>>() {})
                    .returnResult()
                    .getResponseBody();

            assertThat(allEvents).isNotNull();
            assertThat(allEvents)
                    .extracting(AuditEventRecord::eventType)
                    .contains("TOKEN_EXCHANGED", "AUTHORIZATION_DENIED", "TRANSFER_AUTHORIZED");

            var deniedEvents = restClient.get()
                    .uri("/api/audit/events?eventType=AUTHORIZATION_DENIED")
                    .headers(headers -> headers.setBearerAuth(auditorToken))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<AuditEventRecord>>() {})
                    .returnResult()
                    .getResponseBody();

            assertThat(deniedEvents).hasSize(3);
            assertThat(deniedEvents).allSatisfy(event -> {
                assertThat(event.actor()).isEqualTo("edge-gateway");
                assertThat(event.tenant()).isEqualTo("tenant-a");
            });

            var blankFilterEvents = restClient.get()
                    .uri("/api/audit/events?eventType=   ")
                    .headers(headers -> headers.setBearerAuth(auditorToken))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<AuditEventRecord>>() {})
                    .returnResult()
                    .getResponseBody();

            assertThat(blankFilterEvents).isNotEmpty();
        }

    }

}
