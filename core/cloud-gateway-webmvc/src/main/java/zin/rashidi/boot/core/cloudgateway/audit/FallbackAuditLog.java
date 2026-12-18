package zin.rashidi.boot.core.cloudgateway.audit;

import java.util.List;

public interface FallbackAuditLog {

    List<FallbackIncidentRecord> findAll();

    List<FallbackIncidentRecord> findByService(String service);

}
