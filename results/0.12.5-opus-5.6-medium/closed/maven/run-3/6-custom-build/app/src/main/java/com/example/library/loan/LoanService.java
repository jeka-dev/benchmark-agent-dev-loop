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

    static final int MAX_ACTIVE_LOANS = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final LoanMapper mapper;
    private final TransactionOperations transaction;

    /**
     * Serializes borrowing, so that simultaneous requests for different books cannot take a
     * borrower over the limit. An in-process lock is enough because the database is in-process too.
     */
    private final Lock borrowing = new ReentrantLock();

    public LoanService(
            BookRepository books, LoanRepository loans, LoanMapper mapper, TransactionOperations transaction) {
        this.books = books;
        this.loans = loans;
        this.mapper = mapper;
        this.transaction = transaction;
    }

    public LoanResponse borrowBook(Long bookId, String borrower) {
        // The transaction must commit before the lock is released, hence no @Transactional here
        borrowing.lock();
        try {
            return transaction.execute(status -> createLoan(bookId, borrower));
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
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_ACTIVE_LOANS) {
            throw new ConflictException(
                    "Borrower " + borrower + " already has " + MAX_ACTIVE_LOANS + " books on loan");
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
