package zin.rashidi.boot.security.methodauthorization.employee;

public interface DepartmentAccess {

    boolean isMemberOf(String department, String username);

}
