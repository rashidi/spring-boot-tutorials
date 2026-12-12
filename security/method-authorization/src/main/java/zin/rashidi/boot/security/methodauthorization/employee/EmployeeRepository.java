package zin.rashidi.boot.security.methodauthorization.employee;

import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

interface EmployeeRepository extends CrudRepository<Employee, Long> {

    List<Employee> findAllByOrderByUsernameAsc();

    List<Employee> findAllByDepartmentIgnoreCaseOrderByUsernameAsc(String department);

    Optional<Employee> findByUsername(String username);

}
