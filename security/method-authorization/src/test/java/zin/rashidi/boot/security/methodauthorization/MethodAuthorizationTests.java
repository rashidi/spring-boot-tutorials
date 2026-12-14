package zin.rashidi.boot.security.methodauthorization;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.client.RestTestClient;
import zin.rashidi.boot.security.methodauthorization.access.MaskTaxIdHandler;
import zin.rashidi.boot.security.methodauthorization.employee.UpdateSalaryRequest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = RANDOM_PORT)
@Sql(statements = {
        "TRUNCATE TABLE security_audit_events, employees, user_accounts RESTART IDENTITY;",
        """
        INSERT INTO user_accounts (username, password, role, enabled)
        VALUES ('alice', '{noop}secret', 'EMPLOYEE', TRUE),
               ('bob', '{noop}secret', 'EMPLOYEE', TRUE),
               ('carol', '{noop}secret', 'MANAGER', TRUE),
               ('diana', '{noop}secret', 'HR', TRUE),
               ('erin', '{noop}secret', 'ADMIN', TRUE),
               ('frank', '{noop}secret', 'EMPLOYEE', FALSE);
        """,
        """
        INSERT INTO employees (username, full_name, department, title, salary, tax_id)
        VALUES ('alice', 'Alice Tan', 'Engineering', 'Software Engineer', 95000.00, '111-22-3333'),
               ('bob', 'Bob Lim', 'Engineering', 'Platform Engineer', 102000.00, '222-33-4444'),
               ('carol', 'Carol Ng', 'Engineering', 'Engineering Manager', 135000.00, '333-44-5555'),
               ('diana', 'Diana Ong', 'People', 'HR Business Partner', 110000.00, '444-55-6666'),
               ('erin', 'Erin Raj', 'Platform', 'Security Administrator', 145000.00, '555-66-7777');
        """
})
@DisplayName("Given an HR employee directory protected by Spring Security method authorization")
class MethodAuthorizationTests {

    @Autowired
    private RestTestClient restClient;

    @Nested
    @DisplayName("Given unauthenticated or invalid credentials")
    class AuthenticationBoundaries {

        @Test
        @DisplayName("When GET /api/employees is requested without credentials, Then status is 401 Unauthorized with RFC 9457 ProblemDetail")
        void rejectsUnauthenticatedRequest() {
            restClient.get()
                    .uri("/api/employees")
                    .exchange()
                    .expectStatus().isUnauthorized()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Unauthorized")
                    .jsonPath("$.type").isEqualTo("https://rashidi.zin.my/problems/unauthorized")
                    .jsonPath("$.detail").isEqualTo("Authentication required");
        }

        @Test
        @DisplayName("When GET /api/employees is requested with an unknown username, Then status is 401 Unauthorized")
        void rejectsUnknownUser() {
            restClient.get()
                    .uri("/api/employees")
                    .headers(headers -> headers.setBasicAuth("ghost", "secret"))
                    .exchange()
                    .expectStatus().isUnauthorized()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        @DisplayName("When GET /api/employees is requested with a disabled account, Then status is 401 Unauthorized")
        void rejectsDisabledAccount() {
            restClient.get()
                    .uri("/api/employees")
                    .headers(headers -> headers.setBasicAuth("frank", "secret"))
                    .exchange()
                    .expectStatus().isUnauthorized()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

    }

    @Nested
    @DisplayName("Given field-level return object authorization with @AuthorizeReturnObject")
    class FieldLevelAuthorization {

        @Test
        @DisplayName("When an employee views their own profile, Then unmasked salary and taxId are returned")
        void employeeSeesOwnSensitiveFields() {
            restClient.get()
                    .uri("/api/employees/{username}", "alice")
                    .headers(headers -> headers.setBasicAuth("alice", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.id").isEqualTo(1)
                    .jsonPath("$.username").isEqualTo("alice")
                    .jsonPath("$.fullName").isEqualTo("Alice Tan")
                    .jsonPath("$.department").isEqualTo("Engineering")
                    .jsonPath("$.title").isEqualTo("Software Engineer")
                    .jsonPath("$.salary").isEqualTo(95000.00)
                    .jsonPath("$.taxId").isEqualTo("111-22-3333");
        }

        @Test
        @DisplayName("When an employee views a peer's profile, Then salary is redacted to null and taxId is masked")
        void employeeSeesRedactedSensitiveFieldsForPeers() {
            restClient.get()
                    .uri("/api/employees/{username}", "bob")
                    .headers(headers -> headers.setBasicAuth("alice", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.username").isEqualTo("bob")
                    .jsonPath("$.fullName").isEqualTo("Bob Lim")
                    .jsonPath("$.department").isEqualTo("Engineering")
                    .jsonPath("$.title").isEqualTo("Platform Engineer")
                    .jsonPath("$.salary").value(salary -> assertThat(salary).isNull())
                    .jsonPath("$.taxId").isEqualTo(MaskTaxIdHandler.MASKED_TAX_ID);
        }

        @Test
        @DisplayName("When an employee lists all employees, Then only their own sensitive fields are unmasked")
        void employeeListsAllWithPeerSensitiveFieldsMasked() {
            restClient.get()
                    .uri("/api/employees")
                    .headers(headers -> headers.setBasicAuth("alice", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.length()").isEqualTo(5)
                    .jsonPath("$[0].username").isEqualTo("alice")
                    .jsonPath("$[0].salary").isEqualTo(95000.00)
                    .jsonPath("$[0].taxId").isEqualTo("111-22-3333")
                    .jsonPath("$[1].username").isEqualTo("bob")
                    .jsonPath("$[1].salary").value(salary -> assertThat(salary).isNull())
                    .jsonPath("$[1].taxId").isEqualTo(MaskTaxIdHandler.MASKED_TAX_ID);
        }

        @Test
        @DisplayName("When HR views another employee's profile, Then unmasked salary and taxId are returned")
        void hrSeesAllSensitiveFields() {
            restClient.get()
                    .uri("/api/employees/{username}", "bob")
                    .headers(headers -> headers.setBasicAuth("diana", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.username").isEqualTo("bob")
                    .jsonPath("$.salary").isEqualTo(102000.00)
                    .jsonPath("$.taxId").isEqualTo("222-33-4444");
        }

        @Test
        @DisplayName("When ADMIN lists all employees, Then RoleHierarchy inherits HR access and returns all unmasked fields")
        void adminInheritsHrAccessViaRoleHierarchy() {
            restClient.get()
                    .uri("/api/employees")
                    .headers(headers -> headers.setBasicAuth("erin", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.length()").isEqualTo(5)
                    .jsonPath("$[0].salary").isEqualTo(95000.00)
                    .jsonPath("$[0].taxId").isEqualTo("111-22-3333")
                    .jsonPath("$[1].salary").isEqualTo(102000.00)
                    .jsonPath("$[1].taxId").isEqualTo("222-33-4444");
        }

        @Test
        @DisplayName("When an employee requests a nonexistent username, Then status is 404 Not Found with RFC 9457 ProblemDetail")
        void returnsNotFoundForUnknownEmployee() {
            restClient.get()
                    .uri("/api/employees/{username}", "unknown")
                    .headers(headers -> headers.setBasicAuth("alice", "secret"))
                    .exchange()
                    .expectStatus().isNotFound()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Employee Not Found")
                    .jsonPath("$.type").isEqualTo("https://rashidi.zin.my/problems/employee-not-found")
                    .jsonPath("$.detail").isEqualTo("Employee not found: unknown");
        }

    }

    @Nested
    @DisplayName("Given department inspection protected by a custom SpEL authorization bean")
    class DepartmentAuthorization {

        @Test
        @DisplayName("When a manager inspects their own department, Then members are returned with peer sensitive fields redacted")
        void managerCanInspectOwnDepartment() {
            restClient.get()
                    .uri("/api/employees/department/{department}", "Engineering")
                    .headers(headers -> headers.setBasicAuth("carol", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.length()").isEqualTo(3)
                    .jsonPath("$[0].username").isEqualTo("alice")
                    .jsonPath("$[0].salary").value(salary -> assertThat(salary).isNull())
                    .jsonPath("$[0].taxId").isEqualTo(MaskTaxIdHandler.MASKED_TAX_ID)
                    .jsonPath("$[2].username").isEqualTo("carol")
                    .jsonPath("$[2].salary").isEqualTo(135000.00)
                    .jsonPath("$[2].taxId").isEqualTo("333-44-5555");
        }

        @Test
        @DisplayName("When a manager inspects a different department, Then status is 403 Forbidden and the denial is audited")
        void managerCannotInspectOtherDepartment() {
            restClient.get()
                    .uri("/api/employees/department/{department}", "People")
                    .headers(headers -> headers.setBasicAuth("carol", "secret"))
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Access Denied")
                    .jsonPath("$.type").isEqualTo("https://rashidi.zin.my/problems/access-denied");

            restClient.get()
                    .uri("/api/audit/events")
                    .headers(headers -> headers.setBasicAuth("erin", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.length()").isEqualTo(1)
                    .jsonPath("$[0].eventType").isEqualTo("AUTHORIZATION_DENIED")
                    .jsonPath("$[0].actor").isEqualTo("carol")
                    .jsonPath("$[0].target").isEqualTo("EmployeeService#findByDepartment");
        }

        @Test
        @DisplayName("When a regular employee inspects their own department, Then status is 403 Forbidden")
        void regularEmployeeCannotInspectDepartment() {
            restClient.get()
                    .uri("/api/employees/department/{department}", "Engineering")
                    .headers(headers -> headers.setBasicAuth("alice", "secret"))
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        @DisplayName("When HR inspects any department, Then all members are returned with unmasked sensitive fields")
        void hrCanInspectAnyDepartment() {
            restClient.get()
                    .uri("/api/employees/department/{department}", "Engineering")
                    .headers(headers -> headers.setBasicAuth("diana", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.length()").isEqualTo(3)
                    .jsonPath("$[0].salary").isEqualTo(95000.00)
                    .jsonPath("$[0].taxId").isEqualTo("111-22-3333");
        }

    }

    @Nested
    @DisplayName("Given stateless cookie-based CSRF protection")
    class CsrfProtection {

        @Test
        @DisplayName("When GET /api/csrf is requested by an authenticated user, Then an HttpOnly XSRF-TOKEN cookie and masked CSRF token are returned without creating a session")
        void issuesStatelessCsrfTokenCookie() {
            var result = restClient.get()
                    .uri("/api/csrf")
                    .headers(headers -> headers.setBasicAuth("diana", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(CsrfTokenPayload.class)
                    .returnResult();

            var setCookies = result.getResponseHeaders().get(HttpHeaders.SET_COOKIE);
            assertThat(setCookies)
                    .isNotNull()
                    .anySatisfy(cookie -> assertThat(cookie)
                            .startsWith("XSRF-TOKEN=")
                            .contains("HttpOnly"))
                    .noneMatch(cookie -> cookie.startsWith("JSESSIONID="));

            var body = result.getResponseBody();
            assertThat(body).isNotNull();
            assertThat(body.headerName()).isEqualTo("X-XSRF-TOKEN");
            assertThat(body.parameterName()).isEqualTo("_csrf");
            assertThat(body.token()).isNotBlank();
        }

        @Test
        @DisplayName("When PATCH /api/employees/{username}/salary is called without a CSRF token, Then status is 403 Forbidden with RFC 9457 ProblemDetail")
        void rejectsStateChangingRequestWithoutCsrfToken() {
            restClient.patch()
                    .uri("/api/employees/{username}/salary", "alice")
                    .headers(headers -> headers.setBasicAuth("diana", "secret"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new UpdateSalaryRequest(new BigDecimal("105000.00")))
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Access Denied")
                    .jsonPath("$.type").isEqualTo("https://rashidi.zin.my/problems/access-denied")
                    .jsonPath("$.detail").isEqualTo("Invalid or missing CSRF token");
        }

    }

    @Nested
    @DisplayName("Given salary updates enforcing HR privileges and separation of duties")
    class SalaryUpdateAuthorization {

        @Test
        @DisplayName("When HR updates another employee's salary, Then the salary is persisted and a SALARY_UPDATED audit event is recorded")
        void hrUpdatesAnotherEmployeesSalary() {
            var csrf = fetchCsrfToken("diana", "secret");

            restClient.patch()
                    .uri("/api/employees/{username}/salary", "alice")
                    .headers(headers -> {
                        headers.setBasicAuth("diana", "secret");
                        csrf.applyTo(headers);
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new UpdateSalaryRequest(new BigDecimal("105000.00")))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.username").isEqualTo("alice")
                    .jsonPath("$.salary").isEqualTo(105000.00)
                    .jsonPath("$.taxId").isEqualTo("111-22-3333");

            restClient.get()
                    .uri("/api/audit/events")
                    .headers(headers -> headers.setBasicAuth("erin", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.length()").isEqualTo(1)
                    .jsonPath("$[0].eventType").isEqualTo("SALARY_UPDATED")
                    .jsonPath("$[0].actor").isEqualTo("diana")
                    .jsonPath("$[0].target").isEqualTo("alice")
                    .jsonPath("$[0].detail").isEqualTo("Salary changed from 95000.00 to 105000.00");
        }

        @Test
        @DisplayName("When ADMIN updates another employee's salary, Then RoleHierarchy grants HR access and persists the change")
        void adminUpdatesSalaryViaRoleHierarchy() {
            var csrf = fetchCsrfToken("erin", "secret");

            restClient.patch()
                    .uri("/api/employees/{username}/salary", "bob")
                    .headers(headers -> {
                        headers.setBasicAuth("erin", "secret");
                        csrf.applyTo(headers);
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new UpdateSalaryRequest(new BigDecimal("112000.00")))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.username").isEqualTo("bob")
                    .jsonPath("$.salary").isEqualTo(112000.00);
        }

        @Test
        @DisplayName("When HR attempts to update their own salary, Then separation of duties rejects the request with 403 Forbidden and audits the denial")
        void hrCannotUpdateOwnSalary() {
            var csrf = fetchCsrfToken("diana", "secret");

            restClient.patch()
                    .uri("/api/employees/{username}/salary", "diana")
                    .headers(headers -> {
                        headers.setBasicAuth("diana", "secret");
                        csrf.applyTo(headers);
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new UpdateSalaryRequest(new BigDecimal("200000.00")))
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Access Denied")
                    .jsonPath("$.detail").isEqualTo("Insufficient privileges to perform this operation");

            restClient.get()
                    .uri("/api/audit/events")
                    .headers(headers -> headers.setBasicAuth("erin", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.length()").isEqualTo(1)
                    .jsonPath("$[0].eventType").isEqualTo("AUTHORIZATION_DENIED")
                    .jsonPath("$[0].actor").isEqualTo("diana")
                    .jsonPath("$[0].target").isEqualTo("EmployeeService#updateSalary");
        }

        @Test
        @DisplayName("When a manager attempts to update an employee's salary, Then status is 403 Forbidden")
        void managerCannotUpdateSalary() {
            var csrf = fetchCsrfToken("carol", "secret");

            restClient.patch()
                    .uri("/api/employees/{username}/salary", "alice")
                    .headers(headers -> {
                        headers.setBasicAuth("carol", "secret");
                        csrf.applyTo(headers);
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new UpdateSalaryRequest(new BigDecimal("100000.00")))
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.detail").isEqualTo("Insufficient privileges to perform this operation");
        }

        @Test
        @DisplayName("When HR attempts to update the salary of an unknown employee, Then status is 404 Not Found with RFC 9457 ProblemDetail")
        void returnsNotFoundWhenUpdatingUnknownEmployeeSalary() {
            var csrf = fetchCsrfToken("diana", "secret");

            restClient.patch()
                    .uri("/api/employees/{username}/salary", "missing")
                    .headers(headers -> {
                        headers.setBasicAuth("diana", "secret");
                        csrf.applyTo(headers);
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new UpdateSalaryRequest(new BigDecimal("100000.00")))
                    .exchange()
                    .expectStatus().isNotFound()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .expectBody()
                    .jsonPath("$.title").isEqualTo("Employee Not Found");
        }

        @Test
        @DisplayName("When HR submits a non-positive salary, Then status is 400 Bad Request with RFC 9457 ProblemDetail")
        void rejectsInvalidSalaryPayload() {
            var csrf = fetchCsrfToken("diana", "secret");

            restClient.patch()
                    .uri("/api/employees/{username}/salary", "alice")
                    .headers(headers -> {
                        headers.setBasicAuth("diana", "secret");
                        csrf.applyTo(headers);
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new UpdateSalaryRequest(new BigDecimal("-10.00")))
                    .exchange()
                    .expectStatus().isBadRequest()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

    }

    @Nested
    @DisplayName("Given the security audit log endpoint restricted to ADMIN")
    class SecurityAuditAuthorization {

        @Test
        @DisplayName("When HR requests GET /api/audit/events, Then status is 403 Forbidden and the denial is recorded for ADMIN inspection")
        void rejectsNonAdminAuditLogAccessAndRecordsDenial() {
            restClient.get()
                    .uri("/api/audit/events")
                    .headers(headers -> headers.setBasicAuth("diana", "secret"))
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);

            restClient.get()
                    .uri("/api/audit/events")
                    .headers(headers -> headers.setBasicAuth("erin", "secret"))
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.length()").isEqualTo(1)
                    .jsonPath("$[0].id").isEqualTo(1)
                    .jsonPath("$[0].eventType").isEqualTo("AUTHORIZATION_DENIED")
                    .jsonPath("$[0].actor").isEqualTo("diana")
                    .jsonPath("$[0].target").isEqualTo("SecurityAuditService#findAll")
                    .jsonPath("$[0].detail").isEqualTo("Method authorization denied for SecurityAuditService#findAll")
                    .jsonPath("$[0].occurredAt").isNotEmpty();
        }

    }

    private CsrfContext fetchCsrfToken(String username, String password) {
        var result = restClient.get()
                .uri("/api/csrf")
                .headers(headers -> headers.setBasicAuth(username, password))
                .exchange()
                .expectStatus().isOk()
                .expectBody(CsrfTokenPayload.class)
                .returnResult();

        var setCookie = result.getResponseHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).isNotNull();
        var cookie = setCookie.split(";", 2)[0];
        var body = result.getResponseBody();
        assertThat(body).isNotNull();
        return new CsrfContext(cookie, body.headerName(), body.token());
    }

    private record CsrfTokenPayload(String headerName, String parameterName, String token) {
    }

    private record CsrfContext(String cookie, String headerName, String token) {

        void applyTo(HttpHeaders headers) {
            headers.add(HttpHeaders.COOKIE, cookie);
            headers.set(headerName, token);
        }

    }

}
