package zin.rashidi.boot.security.methodauthorization.audit;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

interface AuditEventRepository extends CrudRepository<AuditEvent, Long> {

    List<AuditEvent> findAllByOrderByIdAsc();

}
