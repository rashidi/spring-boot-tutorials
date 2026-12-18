package zin.rashidi.boot.core.cloudgateway.routing;

import java.util.UUID;

import org.springframework.stereotype.Component;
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

        var response = next.handle(enriched);
        response.headers().set(GatewayHeaders.CORRELATION_ID, correlationId);
        return response;
    }

}
