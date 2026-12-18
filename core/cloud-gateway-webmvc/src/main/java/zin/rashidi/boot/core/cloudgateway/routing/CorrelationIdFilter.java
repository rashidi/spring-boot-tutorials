package zin.rashidi.boot.core.cloudgateway.routing;

import java.io.IOException;
import java.util.UUID;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

@Component
class CorrelationIdFilter implements HandlerFilterFunction<ServerResponse, ServerResponse> {

    @Override
    public ServerResponse filter(ServerRequest request, HandlerFunction<ServerResponse> next) throws Exception {
        var incoming = request.headers().firstHeader(GatewayHeaders.CORRELATION_ID);
        var correlationId = (incoming != null && !incoming.isBlank())
                ? incoming
                : UUID.randomUUID().toString();

        var enriched = ServerRequest.from(request)
                .headers(headers -> headers.set(GatewayHeaders.CORRELATION_ID, correlationId))
                .build();

        return new CorrelatedServerResponse(next.handle(enriched), correlationId);
    }

    private record CorrelatedServerResponse(ServerResponse delegate, String correlationId) implements ServerResponse {

        @Override
        public HttpStatusCode statusCode() {
            return delegate.statusCode();
        }

        @Override
        public HttpHeaders headers() {
            var copy = HttpHeaders.copyOf(delegate.headers());
            copy.set(GatewayHeaders.CORRELATION_ID, correlationId);
            return HttpHeaders.readOnlyHttpHeaders(copy);
        }

        @Override
        public MultiValueMap<String, Cookie> cookies() {
            return delegate.cookies();
        }

        @Override
        public ModelAndView writeTo(HttpServletRequest request, HttpServletResponse response, Context context)
                throws ServletException, IOException {
            response.setHeader(GatewayHeaders.CORRELATION_ID, correlationId);
            return delegate.writeTo(request, response, context);
        }

    }

}
