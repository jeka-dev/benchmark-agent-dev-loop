package com.example.library.loan;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.error.ConflictException;
import com.example.library.error.NotFoundException;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LoanService {

    private static final int MAX_ACTIVE_LOANS = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final LoanMapper mapper;
    private final TransactionTemplate transaction;
    private final Lock borrowLock = new ReentrantLock();

    LoanService(
            LoanRepository loans, BookRepository books, LoanMapper mapper, TransactionTemplate transaction) {
        this.loans = loans;
        this.books = books;
        this.mapper = mapper;
        this.transaction = transaction;
    }

    /**
     * Borrows are handled one at a time, so that concurrent requests for different books cannot take a borrower
     * over the limit. The lock must be held until the transaction has committed, hence no {@code @Transactional}.
     * An in-process lock is enough because the in-memory database is private to this process.
     */
    public LoanResponse borrow(Long bookId, CreateLoanRequest request) {
        borrowLock.lock();
        try {
            return transaction.execute(status -> createLoan(bookId, request.borrower()));
        } finally {
            borrowLock.unlock();
        }
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.markReturned();
        return mapper.toResponse(loan);
    }

    private LoanResponse createLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (loans.countActiveByBorrower(borrower) >= MAX_ACTIVE_LOANS) {
            throw new ConflictException(borrower + " already has " + MAX_ACTIVE_LOANS + " books on loan");
        }
        return mapper.toResponse(loans.save(new Loan(book, borrower)));
    }
}
