package com.example.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
public class Loan {

    static final int MAX_BORROWER_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(nullable = false, length = MAX_BORROWER_LENGTH)
    private String borrower;

    @Column(nullable = false)
    private boolean returned;

    protected Loan() {
    }

    /** Opens a loan, making the book unavailable. */
    public Loan(Book book, String borrower) {
        this.book = book;
        this.borrower = borrower;
        book.setAvailable(false);
    }

    /** Closes the loan, making the book available again. */
    public void close() {
        returned = true;
        book.setAvailable(true);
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
