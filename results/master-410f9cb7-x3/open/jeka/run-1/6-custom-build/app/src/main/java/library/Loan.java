package library;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;

@Entity
public class Loan {

    static final int MAX_BORROWER_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(nullable = false, length = MAX_BORROWER_LENGTH)
    private String borrower;

    @Column(nullable = false)
    private boolean returned;

    /**
     * Makes all but one of the concurrent returns of the same loan fail. The version of the book is not enough: the book
     * is loaded after the loan, so it can be up to date while the loan is not.
     */
    @Version
    private long version;

    protected Loan() {
        // for JPA
    }

    /** Borrows the book: fails if it is already on loan. */
    public Loan(Book book, String borrower) {
        book.borrow();
        this.book = book;
        this.borrower = borrower;
    }

    void giveBack() {
        if (returned) {
            throw new ConflictException("Loan " + id + " is already returned");
        }
        returned = true;
        book.giveBack();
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
