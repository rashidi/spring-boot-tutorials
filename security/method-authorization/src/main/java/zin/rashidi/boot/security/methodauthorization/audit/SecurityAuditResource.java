package zin.rashidi.boot.security.methodauthorization.audit;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit/events")
class SecurityAuditResource {

    private final SecurityAuditLog auditLog;

    SecurityAuditResource(SecurityAuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @GetMapping
    List<AuditEventRecord> findAll() {
        return auditLog.findAll();
    }

}
