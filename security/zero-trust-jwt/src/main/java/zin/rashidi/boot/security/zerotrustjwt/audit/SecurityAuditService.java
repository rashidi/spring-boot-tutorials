package zin.rashidi.boot.security.zerotrustjwt.audit;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

@Service
class SecurityAuditService {

    private final AuditEventRepository repository;

    SecurityAuditService(AuditEventRepository repository) {
        this.repository = repository;
    }

    @PreAuthorize("hasAuthority('SCOPE_audit:read')")
    List<AuditEventRecord> findEvents(String eventType) {
        var events = (eventType == null || eventType.isBlank())
                ? repository.findAllByOrderByIdAsc()
                : repository.findAllByEventTypeOrderByIdAsc(eventType);
        return events.stream()
                .map(AuditEvent::toRecord)
                .toList();
    }

}
