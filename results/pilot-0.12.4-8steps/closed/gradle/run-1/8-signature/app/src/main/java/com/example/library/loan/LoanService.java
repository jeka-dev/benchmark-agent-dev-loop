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

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final LoanMapper loanMapper;
    private final TransactionTemplate transaction;

    /**
     * Makes counting a borrower's loans and adding one atomic, so that concurrent requests cannot exceed the limit.
     * A JVM lock is enough because the in-memory database is never shared with another process.
     */
    private final Lock borrowing = new ReentrantLock();

    LoanService(LoanRepository loans, BookRepository books, LoanMapper loanMapper, TransactionTemplate transaction) {
        this.loans = loans;
        this.books = books;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    public LoanResponse borrow(Long bookId, LoanRequest request) {
        // The transaction must be committed before the lock is released, hence no @Transactional here.
        borrowing.lock();
        try {
            return transaction.execute(status -> openLoan(bookId, request.borrower()));
        } finally {
            borrowing.unlock();
        }
    }

    private LoanResponse openLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.close();
        return loanMapper.toResponse(loan);
    }
}
