package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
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
    private final Object borrowLock = new Object();

    public LoanService(LoanRepository loans, BookRepository books, LoanMapper loanMapper,
            TransactionOperations transaction) {
        this.loans = loans;
        this.books = books;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    /**
     * Borrows one at a time, each transaction being committed before the next one starts: otherwise concurrent
     * requests for different books could each count the borrower's loans before the others are saved, and exceed
     * the limit. A lock in this process is enough because the in-memory database is not shared with any other;
     * with a shared database, this would have to become a database lock.
     */
    public LoanResponse borrowBook(Long bookId, CreateLoanRequest request) {
        synchronized (borrowLock) {
            return transaction.execute(status -> doBorrowBook(bookId, request.borrower()));
        }
    }

    private LoanResponse doBorrowBook(Long bookId, String borrower) {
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
    public LoanResponse returnBook(Long loanId) {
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
