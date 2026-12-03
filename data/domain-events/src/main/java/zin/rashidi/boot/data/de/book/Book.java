package zin.rashidi.boot.data.de.book;

import org.springframework.data.domain.AbstractAggregateRoot;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;

/**
 * @author Rashidi Zin
 */
@Entity
public class Book extends AbstractAggregateRoot<Book> {

    @Id
    @GeneratedValue
    private Long id;
    private String title;
    private String author;
    private Long isbn;

    public Long getIsbn() {
        return isbn;
    }

    public Book purchase() {
        registerEvent(new BookPurchaseEvent(this));
        return this;
    }

}
