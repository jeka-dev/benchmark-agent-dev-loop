package com.example.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;

@Entity
class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Makes one of two concurrent returns of the same loan fail. */
    @Version
    private long version;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Book book;

    @Column(nullable = false)
    private String borrower;

    @Column(nullable = false)
    private boolean returned;

    protected Loan() {
        // for JPA
    }

    Loan(Book book, String borrower) {
        this.book = book;
        this.borrower = borrower;
    }

    Long getId() {
        return id;
    }

    Book getBook() {
        return book;
    }

    String getBorrower() {
        return borrower;
    }

    boolean isReturned() {
        return returned;
    }

    void close() {
        if (returned) {
            throw new ConflictException("Loan " + id + " is already returned");
        }
        returned = true;
        book.giveBack();
    }

}
