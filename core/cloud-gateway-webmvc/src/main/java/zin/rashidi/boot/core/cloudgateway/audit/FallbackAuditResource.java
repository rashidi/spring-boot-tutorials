package zin.rashidi.boot.core.cloudgateway.audit;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/gateway/fallbacks")
class FallbackAuditResource {

    private final FallbackAuditLog auditLog;

    FallbackAuditResource(FallbackAuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @GetMapping
    List<FallbackIncidentRecord> findFallbacks(@RequestParam(required = false) String service) {
        if (service != null && !service.isBlank()) {
            return auditLog.findByService(service);
        }
        return auditLog.findAll();
    }

}
