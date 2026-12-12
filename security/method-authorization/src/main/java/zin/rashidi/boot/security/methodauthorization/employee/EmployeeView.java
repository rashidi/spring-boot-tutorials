package zin.rashidi.boot.security.methodauthorization.employee;

import java.math.BigDecimal;

class EmployeeView implements EmployeeProfile {

    private final Long id;
    private final String username;
    private final String fullName;
    private final String department;
    private final String title;
    private final BigDecimal salary;
    private final String taxId;

    EmployeeView(
            Long id,
            String username,
            String fullName,
            String department,
            String title,
            BigDecimal salary,
            String taxId
    ) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.department = department;
        this.title = title;
        this.salary = salary;
        this.taxId = taxId;
    }

    static EmployeeProfile from(Employee employee) {
        return new EmployeeView(
                employee.id(),
                employee.username(),
                employee.fullName(),
                employee.department(),
                employee.title(),
                employee.salary(),
                employee.taxId()
        );
    }

    @Override
    public Long getId() {
        return id;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getFullName() {
        return fullName;
    }

    @Override
    public String getDepartment() {
        return department;
    }

    @Override
    public String getTitle() {
        return title;
    }

    @Override
    public BigDecimal getSalary() {
        return salary;
    }

    @Override
    public String getTaxId() {
        return taxId;
    }

}
