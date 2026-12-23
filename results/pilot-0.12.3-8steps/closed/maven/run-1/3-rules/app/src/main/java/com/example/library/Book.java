package com.example.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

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

    protected Book() {
        // for JPA
    }

    public Book(String title, String author) {
        this.title = title;
        this.author = author;
    }

    /** Lends this book, which must be available. */
    public Loan lendTo(String borrower) {
        if (!available) {
            throw new ConflictException("Book " + id + " is already on loan");
        }
        available = false;
        return new Loan(this, borrower);
    }

    void markAvailable() {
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
