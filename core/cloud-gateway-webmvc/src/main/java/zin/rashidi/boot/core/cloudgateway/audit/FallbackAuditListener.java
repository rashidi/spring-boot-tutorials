package zin.rashidi.boot.core.cloudgateway.audit;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import zin.rashidi.boot.core.cloudgateway.resilience.GatewayFallbackEvent;

@Component
class FallbackAuditListener {

    private final FallbackIncidentRepository repository;

    FallbackAuditListener(FallbackIncidentRepository repository) {
        this.repository = repository;
    }

    @EventListener
    void on(GatewayFallbackEvent event) {
        repository.save(new FallbackIncident(
                null,
                event.service(),
                event.originalPath(),
                event.correlationId(),
                event.reason(),
                event.occurredAt()
        ));
    }

}
