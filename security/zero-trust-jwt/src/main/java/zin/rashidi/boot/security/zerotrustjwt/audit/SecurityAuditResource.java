package zin.rashidi.boot.security.zerotrustjwt.audit;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/audit/events")
class SecurityAuditResource {

    private final SecurityAuditService auditService;

    SecurityAuditResource(SecurityAuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    List<AuditEventRecord> findEvents(@RequestParam(required = false) String eventType) {
        return auditService.findEvents(eventType);
    }

}
