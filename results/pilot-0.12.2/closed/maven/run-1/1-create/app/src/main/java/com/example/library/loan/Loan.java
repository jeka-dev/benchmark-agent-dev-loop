package com.example.library.loan;

import com.example.library.book.Book;
import com.example.library.error.ConflictException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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

    @Column(nullable = false)
    private boolean returned;

    protected Loan() {
        // for JPA
    }

    /** Opens a loan, taking the book off the shelf. */
    public Loan(Book book, String borrower) {
        book.markBorrowed();
        this.book = book;
        this.borrower = borrower;
    }

    /** Closes the loan, making the book available again. */
    public void close() {
        if (returned) {
            throw new ConflictException("Loan " + id + " is already returned");
        }
        returned = true;
        book.markReturned();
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
