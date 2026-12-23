package com.example.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

@Entity
class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false)
    private boolean available = true;

    /** Makes one of two concurrent borrowings of the same book fail. */
    @Version
    private long version;

    protected Book() {
        // for JPA
    }

    Book(String title, String author) {
        this.title = title;
        this.author = author;
    }

    /** Marks this book as on loan, and returns the resulting loan. */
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
