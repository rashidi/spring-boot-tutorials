package zin.rashidi.boot.security.methodauthorization.employee;

class EmployeeNotFoundException extends RuntimeException {

    EmployeeNotFoundException(String username) {
        super("Employee not found: " + username);
    }

}
