package zin.rashidi.boot.core.cloudgateway.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import zin.rashidi.boot.core.cloudgateway.resilience.GatewayFallbackEvent;

@Component
class FallbackAuditListener {

    private static final Logger log = LoggerFactory.getLogger(FallbackAuditListener.class);

    private final FallbackIncidentRepository repository;

    FallbackAuditListener(FallbackIncidentRepository repository) {
        this.repository = repository;
    }

    @EventListener
    void on(GatewayFallbackEvent event) {
        try {
            repository.save(new FallbackIncident(
                    null,
                    event.service(),
                    event.originalPath(),
                    event.correlationId(),
                    event.reason(),
                    event.occurredAt()
            ));
        } catch (RuntimeException ex) {
            log.warn("Failed to persist fallback incident for service '{}' (correlationId={})",
                    event.service(), event.correlationId(), ex);
        }
    }

}
