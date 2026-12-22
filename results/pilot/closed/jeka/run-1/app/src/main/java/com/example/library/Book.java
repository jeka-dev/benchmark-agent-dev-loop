package com.example.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import org.hibernate.Length;

@Entity
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = Length.LONG32)
    private String title;

    @Column(nullable = false, length = Length.LONG32)
    private String author;

    @Column(nullable = false)
    private boolean available = true;

    /** Optimistic lock: prevents two concurrent requests from borrowing the same book. */
    @Version
    private long version;

    protected Book() {
        // for JPA
    }

    public Book(String title, String author) {
        this.title = title;
        this.author = author;
    }

    /** Marks this book as borrowed and returns the matching loan. */
    public Loan lendTo(String borrower) {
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
