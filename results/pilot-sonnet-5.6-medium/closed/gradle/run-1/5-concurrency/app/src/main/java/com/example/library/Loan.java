package com.example.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.util.Locale;
import org.hibernate.Length;

@Entity
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(nullable = false, length = Length.LONG32)
    private String borrower;

    /** The borrower's name with case differences removed, used to count their loans. */
    @Column(nullable = false, length = Length.LONG32)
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
        // Upper then lower case also matches letters with several lower case forms.
        return borrower.toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
    }

    void markReturned() {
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
