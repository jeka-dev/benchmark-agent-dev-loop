package com.example.library.loan;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.error.ConflictException;
import com.example.library.error.NotFoundException;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

@Service
public class LoanService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final LoanMapper loanMapper;
    private final TransactionOperations transaction;

    /**
     * Makes borrowing one at a time, so that simultaneous requests cannot together exceed the borrower's limit.
     * A JVM lock is enough because the in-memory database is private to this process; a database shared by
     * several instances would need a lock in the database instead.
     */
    private final Lock borrowing = new ReentrantLock();

    public LoanService(
            LoanRepository loans, BookRepository books, LoanMapper loanMapper, TransactionOperations transaction) {
        this.loans = loans;
        this.books = books;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    public LoanResponse borrowBook(Long bookId, LoanRequest request) {
        // The lock surrounds the transaction: the next request must see this loan committed.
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
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.setAvailable(false);
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " has already been returned");
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return loanMapper.toResponse(loan);
    }
}
