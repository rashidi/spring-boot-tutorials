package zin.rashidi.boot.data.jpa.user;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.jdbc.Sql;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.context.annotation.FilterType.ANNOTATION;
import static zin.rashidi.boot.data.jpa.user.User.Status.ACTIVE;

/**
 * @author Rashidi Zin
 */
@Testcontainers
@DataJpaTest(
        properties = "spring.jpa.hibernate.ddl-auto=create-drop",
        includeFilters = @Filter(type = ANNOTATION, classes = EnableJpaRepositories.class)
)
@Sql(statements = {
        "INSERT INTO user (id, name, status) VALUES (UUID_TO_BIN('00000000-0000-0000-0000-000000000001'), 'Rashidi Zin', 0)",
        "INSERT INTO user (id, name, status) VALUES (UUID_TO_BIN('00000000-0000-0000-0000-000000000002'), 'John Doe', 1)"
})
@DisplayName("Given users with a status field")
class UserRepositoryTests {

    @Container
    @ServiceConnection
    private static final MySQLContainer mysql = new MySQLContainer("mysql:lts");

    @Autowired
    private UserRepository users;

    @Test
    @DisplayName("Given there are two users with status ACTIVE and INACTIVE When findAll is invoked Then only ACTIVE users are returned")
    void findAll() {
        assertThat(users.findAll())
                .extracting("status")
                .containsOnly(ACTIVE);
    }

}
