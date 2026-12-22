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

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final LoanMapper mapper;
    private final TransactionOperations transaction;

    /**
     * Serializes borrowing, so that simultaneous requests cannot take a borrower over the limit. A lock in this
     * process is enough because the in-memory database is not shared with any other one.
     */
    private final Lock borrowing = new ReentrantLock();

    public LoanService(
            LoanRepository loans, BookRepository books, LoanMapper mapper, TransactionOperations transaction) {
        this.loans = loans;
        this.books = books;
        this.mapper = mapper;
        this.transaction = transaction;
    }

    public LoanResponse borrow(Long bookId, CreateLoanRequest request) {
        borrowing.lock();
        try {
            // The transaction must be committed before the lock is released, hence no @Transactional here.
            return transaction.execute(status -> createLoan(bookId, request.borrower()));
        } finally {
            borrowing.unlock();
        }
    }

    private LoanResponse createLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (countActiveLoans(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    "Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.markBorrowed();
        return mapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    private long countActiveLoans(String borrower) {
        // Compared here because the database cannot change the case of a column of unlimited length.
        return loans.findActiveBorrowers().stream().filter(borrower::equalsIgnoreCase).count();
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().markReturned();
        return mapper.toResponse(loan);
    }
}
