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

    static final int MAX_ACTIVE_LOANS = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final LoanMapper mapper;
    private final TransactionTemplate transaction;

    /**
     * Held until the loan is committed, so that concurrent requests for different books cannot exceed the
     * borrower's limit. A JVM lock is enough because the in-memory database belongs to this process alone.
     */
    private final Lock borrowing = new ReentrantLock();

    public LoanService(
            LoanRepository loans, BookRepository books, LoanMapper mapper, TransactionTemplate transaction) {
        this.loans = loans;
        this.books = books;
        this.mapper = mapper;
        this.transaction = transaction;
    }

    public LoanResponse borrow(Long bookId, CreateLoanRequest request) {
        borrowing.lock();
        try {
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
        if (loans.countActiveByBorrower(borrower) >= MAX_ACTIVE_LOANS) {
            throw new ConflictException("Borrower already has " + MAX_ACTIVE_LOANS + " books on loan");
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
