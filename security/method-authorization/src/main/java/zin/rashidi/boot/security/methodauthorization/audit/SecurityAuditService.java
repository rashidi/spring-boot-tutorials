package zin.rashidi.boot.security.methodauthorization.audit;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
class SecurityAuditService implements SecurityAuditLog {

    private final AuditEventRepository repository;

    SecurityAuditService(AuditEventRepository repository) {
        this.repository = repository;
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public List<AuditEventRecord> findAll() {
        return repository.findAllByOrderByIdAsc().stream()
                .map(event -> new AuditEventRecord(
                        event.id(),
                        event.eventType(),
                        event.actor(),
                        event.target(),
                        event.detail(),
                        event.occurredAt()
                ))
                .toList();
    }

}
