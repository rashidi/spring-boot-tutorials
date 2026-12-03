package zin.rashidi.boot.data.de.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.client.RestTestClient;

import zin.rashidi.boot.data.de.TestDataDomainEventsApplication;

/**
 * @author Rashidi Zin
 */
@AutoConfigureRestTestClient
@SpringBootTest(
        classes = TestDataDomainEventsApplication.class,
        properties = "spring.jpa.hibernate.ddl-auto=create",
        webEnvironment = RANDOM_PORT
)
@Sql(statements = {
        "DELETE FROM book",
        "DELETE FROM book_availability",
        "INSERT INTO book (id, title, author, isbn) VALUES (1, 'Say Nothing: A True Story of Murder and Memory in Northern Ireland', 'Patrick Radden Keefe', 9780385543378)",
        "INSERT INTO book_availability (id, isbn, total) VALUES (1, 9780385543378, 100)"
})
@DisplayName("Given a book with available inventory")
class BookPurchaseTests {

    @Autowired
    private BookAvailabilityRepository availabilities;

    @Autowired
    private RestTestClient client;

    @Test
    @DisplayName("Given total book availability is 100 When a book is purchased Then total book availability should be 99")
    void purchase() {
        client.delete().uri("/books/{id}/purchase", 1L)
                .exchange()
                .expectStatus().isOk();

        var availability = availabilities.findByIsbn(9780385543378L);

        assertThat(availability).get()
                .extracting("total")
                .isEqualTo(99);
    }

}
