package zin.rashidi.boot.data.de.availability;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;

/**
 * @author Rashidi Zin
 */
@Entity
class BookAvailability {

    @Id
    @GeneratedValue
    private Long id;

    private Long isbn;

    private Integer total;

    public Integer getTotal() {
        return total;
    }

    public BookAvailability reduceTotal() {
        this.total--;
        return this;
    }

}
