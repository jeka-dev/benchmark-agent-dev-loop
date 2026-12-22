package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.book.Book;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;

@Entity
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Prevents concurrent requests from returning the same loan twice. */
    @Version
    private long version;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false, updatable = false)
    private Book book;

    @Column(nullable = false)
    private String borrower;

    @Column(nullable = false)
    private boolean returned;

    protected Loan() {
        // for JPA
    }

    /** Lends the book, which must be available. */
    public Loan(Book book, String borrower) {
        book.checkOut();
        this.book = book;
        this.borrower = borrower;
    }

    /** Closes this loan and makes the book available again. */
    public void close() {
        if (returned) {
            throw new ConflictException("Loan " + id + " is already returned");
        }
        returned = true;
        book.checkIn();
    }

    public Long getId() {
        return id;
    }

    public Book getBook() {
        return book;
    }

    public String getBorrower() {
        return borrower;
    }

    public boolean isReturned() {
        return returned;
    }

}
