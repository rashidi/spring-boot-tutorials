package zin.rashidi.boot.security.methodauthorization.employee;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/employees")
class EmployeeResource {

    private final EmployeeService employeeService;

    EmployeeResource(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping
    List<EmployeeProfile> findAll() {
        return employeeService.findAll();
    }

    @GetMapping("/{username}")
    EmployeeProfile findByUsername(@PathVariable String username) {
        return employeeService.findByUsername(username);
    }

    @GetMapping("/department/{department}")
    List<EmployeeProfile> findByDepartment(@PathVariable String department) {
        return employeeService.findByDepartment(department);
    }

    @PatchMapping("/{username}/salary")
    EmployeeProfile updateSalary(
            @PathVariable String username,
            @Valid @RequestBody UpdateSalaryRequest request,
            Authentication authentication
    ) {
        return employeeService.updateSalary(username, request.salary(), authentication.getName());
    }

}
