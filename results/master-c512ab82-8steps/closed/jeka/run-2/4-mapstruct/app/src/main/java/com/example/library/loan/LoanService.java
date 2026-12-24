package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class LoanService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final LoanMapper loanMapper;
    private final TransactionTemplate transaction;

    /**
     * Held until the transaction is committed, so that concurrent requests cannot exceed the limit of a borrower.
     * A lock in this JVM is enough, as the in-memory database is not shared with other instances.
     */
    private final Lock borrowLock = new ReentrantLock();

    public LoanService(BookRepository books, LoanRepository loans, LoanMapper loanMapper,
                       TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    public LoanResponse borrowBook(Long bookId, String borrower) {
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
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.setAvailable(false);
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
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
        return loanMapper.toResponse(loan);
    }
}
