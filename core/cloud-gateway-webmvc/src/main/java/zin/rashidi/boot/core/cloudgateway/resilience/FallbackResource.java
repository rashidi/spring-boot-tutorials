package zin.rashidi.boot.core.cloudgateway.resilience;

import java.net.URI;
import java.time.Instant;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.cloud.gateway.server.mvc.common.MvcUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import zin.rashidi.boot.core.cloudgateway.routing.GatewayHeaders;

@RestController
@RequestMapping("/internal/fallback")
class FallbackResource {

    private static final URI PROBLEM_TYPE = URI.create("https://rashidi.zin.my/problems/upstream-unavailable");

    private final ApplicationEventPublisher eventPublisher;

    FallbackResource(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @RequestMapping("/{service}")
    ResponseEntity<ProblemDetail> handleFallback(@PathVariable String service, HttpServletRequest request) {
        var headerCorrelationId = request.getHeader(GatewayHeaders.CORRELATION_ID);
        var correlationId = (headerCorrelationId != null && !headerCorrelationId.isBlank())
                ? headerCorrelationId
                : "unknown";

        var forwardedPath = (String) request.getAttribute(RequestDispatcher.FORWARD_REQUEST_URI);
        var originalPath = (forwardedPath != null) ? forwardedPath : request.getRequestURI();

        var cause = (Throwable) request.getAttribute(MvcUtils.CIRCUITBREAKER_EXECUTION_EXCEPTION_ATTR);
        var reason = (cause != null) ? cause.getClass().getSimpleName() : "Upstream service unavailable";

        eventPublisher.publishEvent(new GatewayFallbackEvent(
                service,
                originalPath,
                correlationId,
                reason,
                Instant.now()
        ));

        var problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The %s service is temporarily unavailable. Please retry later.".formatted(service)
        );
        problem.setType(PROBLEM_TYPE);
        problem.setTitle("Upstream Service Unavailable");
        problem.setProperty("service", service);
        problem.setProperty("correlationId", correlationId);
        problem.setProperty("reason", reason);

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

}
