package zin.rashidi.boot.security.methodauthorization.audit;

import org.aopalliance.intercept.MethodInvocation;
import org.springframework.context.event.EventListener;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.stereotype.Component;
import zin.rashidi.boot.security.methodauthorization.employee.EmployeeProfile;
import zin.rashidi.boot.security.methodauthorization.employee.SalaryUpdatedEvent;

import java.time.Instant;

@Component
class SecurityAuditListener {

    private final AuditEventRepository repository;

    SecurityAuditListener(AuditEventRepository repository) {
        this.repository = repository;
    }

    @EventListener
    void onSalaryUpdated(SalaryUpdatedEvent event) {
        var detail = "Salary changed from %s to %s".formatted(event.previousSalary(), event.newSalary());
        repository.save(new AuditEvent(
                null,
                "SALARY_UPDATED",
                event.updatedBy(),
                event.employeeUsername(),
                detail,
                event.occurredAt()
        ));
    }

    @EventListener
    void onAuthorizationDenied(AuthorizationDeniedEvent<?> event) {
        if (!(event.getSource() instanceof MethodInvocation invocation)) {
            return;
        }
        var declaringClass = invocation.getMethod().getDeclaringClass();
        if (EmployeeProfile.class.isAssignableFrom(declaringClass)) {
            return;
        }
        var actor = event.getAuthentication().get().getName();
        var target = declaringClass.getSimpleName() + "#" + invocation.getMethod().getName();
        repository.save(new AuditEvent(
                null,
                "AUTHORIZATION_DENIED",
                actor,
                target,
                "Method authorization denied for " + target,
                Instant.now()
        ));
    }

}
