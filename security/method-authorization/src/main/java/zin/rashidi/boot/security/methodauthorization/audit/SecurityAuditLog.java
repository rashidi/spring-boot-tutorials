package zin.rashidi.boot.security.methodauthorization.audit;

import java.util.List;

public interface SecurityAuditLog {

    List<AuditEventRecord> findAll();

}
