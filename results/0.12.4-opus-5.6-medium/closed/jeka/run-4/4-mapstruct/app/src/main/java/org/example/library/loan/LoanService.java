package org.example.library.loan;

import org.example.library.ConflictException;
import org.example.library.NotFoundException;
import org.example.library.book.Book;
import org.example.library.book.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class LoanService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;

    /**
     * Serializes the borrowings, so that a borrower can't exceed the limit by borrowing several books at once: row
     * locks don't prevent it, as the books differ. A JVM lock is enough because the in-memory database is private to
     * this process; a database shared by several instances would need a lock in the database.
     */
    private final Lock borrowLock = new ReentrantLock();

    LoanService(BookRepository books, LoanRepository loans, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    public Loan borrow(Long bookId, String borrower) {
        // The transaction must be committed before the lock is released, hence no @Transactional here
        borrowLock.lock();
        try {
            return transaction.execute(status -> doBorrow(bookId, borrower));
        } finally {
            borrowLock.unlock();
        }
    }

    private Loan doBorrow(Long bookId, String borrower) {
        Book book = books.findForUpdateById(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.setAvailable(false);
        return loans.save(new Loan(book, borrower));
    }

    @Transactional
    public Loan returnLoan(Long loanId) {
        Loan loan = loans.findForUpdateById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return loan;
    }
}
