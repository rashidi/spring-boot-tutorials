package zin.rashidi.boot.security.methodauthorization.employee;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authorization.method.HandleAuthorizationDenied;
import zin.rashidi.boot.security.methodauthorization.access.MaskTaxIdHandler;
import zin.rashidi.boot.security.methodauthorization.access.RedactSalaryHandler;

import java.math.BigDecimal;

public interface EmployeeProfile {

    Long getId();

    String getUsername();

    String getFullName();

    String getDepartment();

    String getTitle();

    @PreAuthorize("hasRole('HR') or this.username == authentication.name")
    @HandleAuthorizationDenied(handlerClass = RedactSalaryHandler.class)
    BigDecimal getSalary();

    @PreAuthorize("hasRole('HR') or this.username == authentication.name")
    @HandleAuthorizationDenied(handlerClass = MaskTaxIdHandler.class)
    String getTaxId();

}
