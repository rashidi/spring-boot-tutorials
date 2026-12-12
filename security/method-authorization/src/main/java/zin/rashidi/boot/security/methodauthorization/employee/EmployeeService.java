package zin.rashidi.boot.security.methodauthorization.employee;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authorization.method.AuthorizeReturnObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Service
class EmployeeService {

    private final EmployeeRepository repository;
    private final ApplicationEventPublisher eventPublisher;

    EmployeeService(EmployeeRepository repository, ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    @PreAuthorize("hasRole('EMPLOYEE')")
    @AuthorizeReturnObject
    List<EmployeeProfile> findAll() {
        return repository.findAllByOrderByUsernameAsc().stream()
                .map(EmployeeView::from)
                .toList();
    }

    @PreAuthorize("hasRole('EMPLOYEE')")
    @AuthorizeReturnObject
    EmployeeProfile findByUsername(String username) {
        return repository.findByUsername(username)
                .map(EmployeeView::from)
                .orElseThrow(() -> new EmployeeNotFoundException(username));
    }

    @PreAuthorize("hasRole('HR') or (hasRole('MANAGER') and @departmentAccess.isMemberOf(#department, authentication.name))")
    @AuthorizeReturnObject
    List<EmployeeProfile> findByDepartment(String department) {
        return repository.findAllByDepartmentIgnoreCaseOrderByUsernameAsc(department).stream()
                .map(EmployeeView::from)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('HR') and #username != authentication.name")
    @AuthorizeReturnObject
    EmployeeProfile updateSalary(String username, BigDecimal newSalary, String actor) {
        var existing = repository.findByUsername(username)
                .orElseThrow(() -> new EmployeeNotFoundException(username));

        var saved = repository.save(existing.withSalary(newSalary));

        eventPublisher.publishEvent(new SalaryUpdatedEvent(
                saved.username(),
                actor,
                existing.salary(),
                saved.salary(),
                Instant.now()
        ));

        return EmployeeView.from(saved);
    }

}
