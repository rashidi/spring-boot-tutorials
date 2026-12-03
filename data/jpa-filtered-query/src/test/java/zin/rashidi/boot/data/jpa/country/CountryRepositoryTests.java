package zin.rashidi.boot.data.jpa.country;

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

/**
 * @author Rashidi Zin
 */
@Testcontainers
@DataJpaTest(
        properties = "spring.jpa.hibernate.ddl-auto=create-drop",
        includeFilters = @Filter(type = ANNOTATION, classes = EnableJpaRepositories.class)
)
@Sql(statements = {
        "INSERT INTO country (iso_code, name) VALUES ('DE', 'Germany')",
        "INSERT INTO country (iso_code, name) VALUES ('MY', 'Malaysia')"
})
@DisplayName("Given countries without a status field")
class CountryRepositoryTests {

    @Container
    @ServiceConnection
    private static final MySQLContainer mysql = new MySQLContainer("mysql:lts");

    @Autowired
    private CountryRepository countries;

    @Test
    @DisplayName("Given there are two countries When findAll is invoked Then both countries are returned")
    void findAll() {
        assertThat(countries.findAll())
                .hasSize(2)
                .extracting("isoCode")
                .containsOnly("DE", "MY");
    }

}
