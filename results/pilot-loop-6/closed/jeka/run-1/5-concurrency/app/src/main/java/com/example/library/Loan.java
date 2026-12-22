package com.example.library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

    @ManyToOne(optional = false)
    private Book book;

    @Column(nullable = false)
    private String borrower;

    @Column(nullable = false)
    private boolean returned;

    protected Loan() {
        // for JPA
    }

    /** Borrows the specified book, which becomes unavailable. */
    Loan(Book book, String borrower) {
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + book.getId() + " is already on loan");
        }
        this.book = book;
        this.borrower = borrower;
        book.setAvailable(false);
    }

    /** Returns the borrowed book, which becomes available again. */
    void giveBack() {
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
