package com.example.library;

import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Book book;

    @Column(nullable = false)
    private String borrower;

    /** The borrower's name with case folded away, used to count their loans. */
    @Column(nullable = false, length = 1024)
    private String borrowerKey;

    @Column(nullable = false)
    private boolean returned;

    protected Loan() {
    }

    public Loan(Book book, String borrower) {
        this.book = book;
        this.borrower = borrower;
        this.borrowerKey = keyOf(borrower);
    }

static String keyOf(String borrower) {
    return borrower.toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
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
