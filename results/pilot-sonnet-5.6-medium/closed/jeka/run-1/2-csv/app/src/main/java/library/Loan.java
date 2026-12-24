package library;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Book book;

    private String borrower;
    private boolean returned;

    protected Loan() {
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

    void markReturned() {
        returned = true;
    }
}
