package com.example.library;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class LibraryService {

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final Lock borrowing = new ReentrantLock();

    private static final int MAX_LOANS_PER_BORROWER = 3;

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Saves all the books in one transaction, so either all are added or none. */
    public int addBooks(List<Book> newBooks) {
        return books.saveAll(newBooks).size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(Long id) {
        return books.findById(id).orElseThrow(() -> notFound("Book", id));
    }

    /**
     * Borrowings run one at a time, so that neither a book nor a borrower's limit can be taken twice.
     * The lock is held until after the commit, hence the explicit transaction. It only covers this
     * instance of the application, which is the only one using its in-memory database.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Loan borrow(Long bookId, String borrower) {
        borrowing.lock();
        try {
            return transaction.execute(status -> lend(bookId, borrower));
        } finally {
            borrowing.unlock();
        }
    }

    private Loan lend(Long bookId, String borrower) {
        Book book = books.findById(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw new ResponseStatusException(CONFLICT, "Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ResponseStatusException(CONFLICT,
                    "Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.markBorrowed();
        return loans.save(new Loan(book, borrower));
    }

    public Loan returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw new ResponseStatusException(CONFLICT, "Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().markReturned();
        return loan;
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(NOT_FOUND, type + " " + id + " not found");
    }
}
