package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class LoanService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final LoanMapper loanMapper;
    private final TransactionOperations transaction;

    /**
     * Without it, concurrent loans of different books could exceed the limit of a borrower, as each one would count
     * the loans before the others are committed. A lock of this process is enough as the database is in this process
     * too: with a shared database, it must be replaced by a database lock.
     */
    private final Lock borrowLock = new ReentrantLock();

    public LoanService(BookRepository books, LoanRepository loans, LoanMapper loanMapper,
                       TransactionOperations transaction) {
        this.books = books;
        this.loans = loans;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    public LoanResponse borrow(Long bookId, String borrower) {
        // Not @Transactional: the transaction must be committed before the lock is released
        borrowLock.lock();
        try {
            return transaction.execute(status -> doBorrow(bookId, borrower));
        } finally {
            borrowLock.unlock();
        }
    }

    private LoanResponse doBorrow(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.setAvailable(false);
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse giveBack(Long loanId) {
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
