package com.example.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.util.Locale;

@Entity
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Book book;

    @Column(nullable = false)
    private String borrower;

    /** The borrower name with case folded away, used to count a borrower's loans. */
    @Column(nullable = false, length = 1024)
    private String borrowerKey;

    @Column(nullable = false)
    private boolean returned;

    protected Loan() {
    }

    public Loan(Book book, String borrower) {
        this.book = book;
        this.borrower = borrower;
        this.borrowerKey = borrowerKey(borrower);
    }

    static String borrowerKey(String borrower) {
        // Upper then lower, so that letters with several lower case forms compare equal.
        return borrower.toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
    }

    public void markReturned() {
        returned = true;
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
