package com.example.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

@Entity
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false)
    private boolean available = true;

    /** Makes one of two concurrent changes of the same book fail, instead of silently overwriting the other. */
    @Version
    private long version;

    protected Book() {
        // for JPA
    }

    public Book(String title, String author) {
        this.title = title;
        this.author = author;
    }

    /** Creates a loan of this book, which is then no longer available. */
    Loan lendTo(String borrower) {
        if (!available) {
            throw new ConflictException("Book " + id + " is already on loan");
        }
        available = false;
        return new Loan(this, borrower);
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
