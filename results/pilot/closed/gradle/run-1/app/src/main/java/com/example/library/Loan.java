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

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(nullable = false)
    private String borrower;

    @Column(nullable = false)
    private boolean returned;

    protected Loan() {
        // for JPA
    }

    /** Opens a loan, which makes the book unavailable. */
    public Loan(Book book, String borrower) {
        if (!book.isAvailable()) {
            throw new ConflictException("Book %d is already on loan".formatted(book.getId()));
        }
        this.book = book;
        this.borrower = borrower;
        book.setAvailable(false);
    }

    /** Closes the loan, which makes the book available again. */
    public void close() {
        if (returned) {
            throw new ConflictException("Loan %d is already returned".formatted(id));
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
