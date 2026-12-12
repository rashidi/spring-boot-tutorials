package zin.rashidi.boot.security.methodauthorization.employee;

import java.math.BigDecimal;
import java.time.Instant;

public record SalaryUpdatedEvent(
        String employeeUsername,
        String updatedBy,
        BigDecimal previousSalary,
        BigDecimal newSalary,
        Instant occurredAt
) {
}
