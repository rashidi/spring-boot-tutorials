package zin.rashidi.boot.security.zerotrustjwt.gateway;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;
import zin.rashidi.boot.security.zerotrustjwt.trust.IssuedInternalToken;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustClaims;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustSecurityProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Given ZeroTrustTokenExchangeFilter wrapping an immutable WebMvc.fn ServerResponse")
class ZeroTrustTokenExchangeFilterTests {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("When next returns a response with read-only headers, Then the decorated response adds X-Correlation-Id without mutating the delegate and preserves body, status, and cookies")
    void decoratesImmutableServerResponseWithoutMutation() throws Exception {
        var externalJwt = Jwt.withTokenValue("external-jwt")
                .header("alg", "RS256")
                .subject("alice")
                .claim(ZeroTrustClaims.CLAIM_TENANT, "tenant-a")
                .claim(ZeroTrustClaims.CLAIM_SCOPE, "accounts:read audit:read")
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(externalJwt));

        var publishedEvent = new AtomicReference<Object>();
        var properties = new ZeroTrustSecurityProperties(
                "https://idp.example.com",
                "http://localhost:9000/.well-known/jwks.json",
                "https://gateway.internal",
                "http://localhost:0/.well-known/jwks.json",
                "edge-gateway",
                Duration.ofSeconds(30)
        );
        var filter = new ZeroTrustTokenExchangeFilter(
                request -> new IssuedInternalToken("internal-jwt-value", "jti-1", Instant.now().plusSeconds(30)),
                properties,
                publishedEvent::set
        );

        var servletRequest = new MockHttpServletRequest("GET", "/api/ledger/accounts/ACC-1001");
        servletRequest.addHeader(ZeroTrustClaims.HEADER_CORRELATION_ID, "corr-immutable-1");
        servletRequest.addHeader("X-User-Id", "spoofed-admin");
        var request = ServerRequest.create(servletRequest, List.of(new StringHttpMessageConverter()));

        var delegate = ServerResponse.ok()
                .cookie(new Cookie("trace", "abc"))
                .body("payload");

        assertThatThrownBy(() -> delegate.headers().set(ZeroTrustClaims.HEADER_CORRELATION_ID, "mutated"))
                .isInstanceOf(UnsupportedOperationException.class);

        var decorated = filter.exchangeFor(
                ZeroTrustClaims.AUDIENCE_LEDGER,
                Set.of(ZeroTrustClaims.SCOPE_ACCOUNTS_READ)
        ).filter(request, nextRequest -> {
            assertThat(nextRequest.headers().firstHeader("X-User-Id")).isNull();
            assertThat(nextRequest.headers().firstHeader("Authorization")).isEqualTo("Bearer internal-jwt-value");
            assertThat(nextRequest.headers().firstHeader(ZeroTrustClaims.HEADER_CORRELATION_ID))
                    .isEqualTo("corr-immutable-1");
            return delegate;
        });

        assertThat(decorated.statusCode()).isEqualTo(HttpStatus.OK);
        assertThat(decorated.headers().getFirst(ZeroTrustClaims.HEADER_CORRELATION_ID)).isEqualTo("corr-immutable-1");
        assertThat(decorated.cookies().getFirst("trace")).isNotNull();
        assertThat(decorated.cookies().getFirst("trace").getValue()).isEqualTo("abc");
        assertThat(delegate.headers().getFirst(ZeroTrustClaims.HEADER_CORRELATION_ID)).isNull();
        assertThat(publishedEvent.get()).isInstanceOf(TokenExchangedEvent.class);

        var servletResponse = new MockHttpServletResponse();
        decorated.writeTo(servletRequest, servletResponse, () -> List.of(new StringHttpMessageConverter()));

        assertThat(servletResponse.getHeader(ZeroTrustClaims.HEADER_CORRELATION_ID)).isEqualTo("corr-immutable-1");
        assertThat(servletResponse.getContentAsString()).isEqualTo("payload");
    }

}
