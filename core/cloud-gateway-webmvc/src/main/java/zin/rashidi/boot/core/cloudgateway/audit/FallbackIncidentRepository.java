package zin.rashidi.boot.core.cloudgateway.audit;

import java.util.List;

import org.springframework.data.repository.ListCrudRepository;

interface FallbackIncidentRepository extends ListCrudRepository<FallbackIncident, Long> {

    List<FallbackIncident> findAllByOrderByIdAsc();

    List<FallbackIncident> findAllByServiceOrderByIdAsc(String service);

}
