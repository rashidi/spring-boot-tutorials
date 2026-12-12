package zin.rashidi.boot.security.methodauthorization.employee;

import org.springframework.stereotype.Component;

@Component("departmentAccess")
class DepartmentAccessPolicy implements DepartmentAccess {

    private final EmployeeRepository repository;

    DepartmentAccessPolicy(EmployeeRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean isMemberOf(String department, String username) {
        return repository.findByUsername(username)
                .map(employee -> employee.department().equalsIgnoreCase(department))
                .orElse(false);
    }

}
