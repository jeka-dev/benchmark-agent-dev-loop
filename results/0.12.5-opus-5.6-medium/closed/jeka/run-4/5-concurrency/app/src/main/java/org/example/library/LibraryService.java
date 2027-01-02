package org.example.library;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final Object borrowLock = new Object();

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    public Book createBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Creates all the books, or none if one cannot be saved. */
    public int importBooks(List<Book> newBooks) {
        return books.saveAll(newBooks).size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> notFound("Book", id));
    }

    /**
     * Loans are created one at a time, so that concurrent requests cannot exceed the limit of a borrower. The lock
     * has to be held until the commit, hence the explicit transaction. It is enough because the in-memory database
     * is only used by this process.
     */
    @Transactional(propagation = Propagation.NEVER)
    public Loan borrowBook(long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> createLoan(bookId, borrower));
        }
    }

    private Loan createLoan(long bookId, String borrower) {
        Book book = books.findForUpdateById(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loans.save(new Loan(book, borrower));
    }

    public Loan returnLoan(long loanId) {
        Loan loan = loans.findForUpdateById(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        return loan;
    }

    private static ResponseStatusException notFound(String type, long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }
}
