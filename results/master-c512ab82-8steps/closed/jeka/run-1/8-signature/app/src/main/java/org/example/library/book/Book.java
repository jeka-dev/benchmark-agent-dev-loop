package org.example.library.book;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import org.example.library.ConflictException;

@Entity
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Makes concurrent borrowings of the same book fail, except the first one. */
    @Version
    private long version;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false)
    private boolean available = true;

    protected Book() {
        // for JPA
    }

    public Book(String title, String author) {
        this.title = title;
        this.author = author;
    }

    public void borrow() {
        if (!available) {
            throw new ConflictException("Book " + id + " is already on loan");
        }
        available = false;
    }

    public void giveBack() {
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
