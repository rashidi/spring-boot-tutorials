package zin.rashidi.boot.core.cloudgateway.routing;

import java.util.List;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Given CorrelationIdFilter wrapping an immutable WebMvc.fn ServerResponse")
class CorrelationIdFilterTests {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    @DisplayName("When next returns a response with read-only headers, Then the decorated response adds X-Correlation-Id without mutating the delegate and preserves body, status, and cookies")
    void decoratesImmutableServerResponseWithoutMutation() throws Exception {
        var servletRequest = new MockHttpServletRequest("GET", "/api/catalog/items");
        servletRequest.addHeader(GatewayHeaders.CORRELATION_ID, "corr-immutable-1");
        var request = ServerRequest.create(servletRequest, List.of(new StringHttpMessageConverter()));

        var delegate = ServerResponse.ok()
                .cookie(new Cookie("session", "abc"))
                .body("payload");

        assertThatThrownBy(() -> delegate.headers().set(GatewayHeaders.CORRELATION_ID, "mutated"))
                .isInstanceOf(UnsupportedOperationException.class);

        var decorated = filter.filter(request, nextRequest -> {
            assertThat(nextRequest.headers().firstHeader(GatewayHeaders.CORRELATION_ID))
                    .isEqualTo("corr-immutable-1");
            return delegate;
        });

        assertThat(decorated.statusCode()).isEqualTo(HttpStatus.OK);
        assertThat(decorated.headers().getFirst(GatewayHeaders.CORRELATION_ID)).isEqualTo("corr-immutable-1");
        assertThat(decorated.cookies().getFirst("session")).isNotNull();
        assertThat(decorated.cookies().getFirst("session").getValue()).isEqualTo("abc");
        assertThat(delegate.headers().getFirst(GatewayHeaders.CORRELATION_ID)).isNull();

        var servletResponse = new MockHttpServletResponse();
        decorated.writeTo(servletRequest, servletResponse, () -> List.of(new StringHttpMessageConverter()));

        assertThat(servletResponse.getHeader(GatewayHeaders.CORRELATION_ID)).isEqualTo("corr-immutable-1");
        assertThat(servletResponse.getContentAsString()).isEqualTo("payload");
    }

}
