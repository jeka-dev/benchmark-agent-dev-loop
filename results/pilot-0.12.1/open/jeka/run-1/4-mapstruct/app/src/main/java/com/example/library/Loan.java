package com.example.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.Locale;

@Entity
@Table(indexes = @Index(columnList = "borrowerKey, returned"))
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Book book;

    @Column(nullable = false)
    private String borrower;

    /** Identifies the borrower whatever the case. Up to 3 times longer, as changing the case may expand characters. */
    @Column(nullable = false, length = 3 * 255)
    private String borrowerKey;

    @Column(nullable = false)
    private boolean returned;

    /** Makes concurrent returns of the same loan fail instead of both succeeding. */
    @Version
    private long version;

    protected Loan() {
        // for JPA
    }

    /** Lends the specified book, which must be available. */
    public Loan(Book book, String borrower) {
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + book.getId() + " is already on loan");
        }
        this.book = book;
        this.borrower = borrower;
        this.borrowerKey = borrowerKey(borrower);
        book.setAvailable(false);
    }

    /** Returns the same key for names differing only by case. */
    static String borrowerKey(String borrower) {
        // Upper case first, for letters without one-to-one mapping, as the German sharp s
        return borrower.toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
    }

    /** Gives the book back, making it available again. */
    public void giveBack() {
        if (returned) {
            throw new ConflictException("Loan " + id + " is already returned");
        }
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
