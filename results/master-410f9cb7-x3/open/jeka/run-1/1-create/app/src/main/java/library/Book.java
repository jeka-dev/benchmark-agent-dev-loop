package library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

@Entity
public class Book {

    static final int MAX_TEXT_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = MAX_TEXT_LENGTH)
    private String title;

    @Column(nullable = false, length = MAX_TEXT_LENGTH)
    private String author;

    @Column(nullable = false)
    private boolean available = true;

    /** Makes one of two concurrent borrows (or returns) of the same book fail. */
    @Version
    private long version;

    protected Book() {
        // for JPA
    }

    public Book(String title, String author) {
        this.title = title;
        this.author = author;
    }

    void borrow() {
        if (!available) {
            throw new ConflictException("Book " + id + " is already on loan");
        }
        available = false;
    }

    void giveBack() {
        available = true;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getAuthor() {
        return author;
    }

    public boolean isAvailable() {
        return available;
    }

}
