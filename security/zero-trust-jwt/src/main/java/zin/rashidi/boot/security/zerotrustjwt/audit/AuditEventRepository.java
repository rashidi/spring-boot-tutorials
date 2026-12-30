package zin.rashidi.boot.security.zerotrustjwt.audit;

import java.util.List;

import org.springframework.data.repository.ListCrudRepository;

interface AuditEventRepository extends ListCrudRepository<AuditEvent, Long> {

    List<AuditEvent> findAllByOrderByIdAsc();

    List<AuditEvent> findAllByEventTypeOrderByIdAsc(String eventType);

}
