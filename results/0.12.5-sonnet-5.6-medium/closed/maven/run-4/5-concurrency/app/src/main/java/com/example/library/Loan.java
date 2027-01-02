package com.example.library;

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

    /** The borrower's name with case differences removed, to compare names. */
    @Column(nullable = false)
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

    /** Same notion of "ignoring case" as String.equalsIgnoreCase. */
    static String keyOf(String borrower) {
        return borrower.codePoints()
                .map(c -> Character.toLowerCase(Character.toUpperCase(c)))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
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

    void markReturned() {
        returned = true;
    }
}
