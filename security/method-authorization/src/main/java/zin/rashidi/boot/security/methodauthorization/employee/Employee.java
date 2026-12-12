package zin.rashidi.boot.security.methodauthorization.employee;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.math.BigDecimal;

@Table("employees")
record Employee(
        @Id Long id,
        String username,
        String fullName,
        String department,
        String title,
        BigDecimal salary,
        String taxId
) {

    Employee withSalary(BigDecimal updatedSalary) {
        return new Employee(id, username, fullName, department, title, updatedSalary, taxId);
    }

}
