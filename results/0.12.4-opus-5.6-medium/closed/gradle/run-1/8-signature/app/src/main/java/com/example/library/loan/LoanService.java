package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

@Service
public class LoanService {

    private static final int MAX_ACTIVE_LOANS = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final LoanMapper mapper;
    private final TransactionOperations transaction;

    /**
     * Makes borrowing sequential, so that concurrent requests for different books cannot exceed the
     * borrower's limit. A lock in this process is enough because the in-memory database belongs to it.
     */
    private final Lock borrowLock = new ReentrantLock();

    public LoanService(
            LoanRepository loans, BookRepository books, LoanMapper mapper, TransactionOperations transaction) {
        this.loans = loans;
        this.books = books;
        this.mapper = mapper;
        this.transaction = transaction;
    }

    public LoanResponse borrow(Long bookId, CreateLoanRequest request) {
        borrowLock.lock();
        try {
            // The transaction must be committed before the lock is released.
            return transaction.execute(status -> createLoan(bookId, request.borrower()));
        } finally {
            borrowLock.unlock();
        }
    }

    private LoanResponse createLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book %d not found".formatted(bookId)));
        if (!book.isAvailable()) {
            throw new ConflictException("Book %d is already on loan".formatted(bookId));
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_ACTIVE_LOANS) {
            throw new ConflictException("%s already has %d books on loan".formatted(borrower, MAX_ACTIVE_LOANS));
        }
        book.setAvailable(false);
        return mapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan %d not found".formatted(loanId)));
        if (loan.isReturned()) {
            throw new ConflictException("Loan %d is already returned".formatted(loanId));
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return mapper.toResponse(loan);
    }
}
