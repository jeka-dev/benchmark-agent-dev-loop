package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LoanService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final LoanMapper mapper;
    private final TransactionTemplate transaction;

    /**
     * Borrows run one at a time, so that concurrent requests for different books cannot exceed the
     * borrower's limit. A JVM lock is enough because the in-memory database belongs to this process;
     * a database shared by several instances would need a database lock instead.
     */
    private final Lock borrowLock = new ReentrantLock();

    public LoanService(
            BookRepository books, LoanRepository loans, LoanMapper mapper, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.mapper = mapper;
        this.transaction = transaction;
    }

    public LoanResponse borrow(Long bookId, String borrower) {
        // The lock must outlive the transaction: the next borrow has to see this one committed.
        borrowLock.lock();
        try {
            return transaction.execute(status -> createLoan(bookId, borrower));
        } finally {
            borrowLock.unlock();
        }
    }

    private LoanResponse createLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    "Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.setAvailable(false);
        return mapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return mapper.toResponse(loan);
    }
}
