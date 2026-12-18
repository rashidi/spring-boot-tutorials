package zin.rashidi.boot.core.cloudgateway.audit;

import java.util.List;

import org.springframework.stereotype.Service;

@Service
class FallbackAuditService implements FallbackAuditLog {

    private final FallbackIncidentRepository repository;

    FallbackAuditService(FallbackIncidentRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<FallbackIncidentRecord> findAll() {
        return repository.findAllByOrderByIdAsc().stream()
                .map(FallbackAuditService::toRecord)
                .toList();
    }

    @Override
    public List<FallbackIncidentRecord> findByService(String service) {
        return repository.findAllByServiceOrderByIdAsc(service).stream()
                .map(FallbackAuditService::toRecord)
                .toList();
    }

    private static FallbackIncidentRecord toRecord(FallbackIncident incident) {
        return new FallbackIncidentRecord(
                incident.id(),
                incident.service(),
                incident.originalPath(),
                incident.correlationId(),
                incident.reason(),
                incident.occurredAt()
        );
    }

}
