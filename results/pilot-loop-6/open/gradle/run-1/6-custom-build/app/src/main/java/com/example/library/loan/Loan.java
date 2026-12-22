package com.example.library.loan;

import java.util.Locale;

import com.example.library.book.Book;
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

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(nullable = false)
    private String borrower;

    /** Borrower name in the form used for comparisons. Upper-casing can triple the length of a name. */
    @Column(nullable = false, length = 3 * 255)
    private String borrowerKey;

    @Column(nullable = false)
    private boolean returned;

    protected Loan() {
        // for JPA
    }

    public Loan(Book book, String borrower) {
        this.book = book;
        this.borrower = borrower;
        this.borrowerKey = borrowerKey(borrower);
    }

    /** Names that only differ by case have the same key. */
    static String borrowerKey(String borrower) {
        return borrower.toUpperCase(Locale.ROOT);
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

    public void setReturned(boolean returned) {
        this.returned = returned;
    }
}
