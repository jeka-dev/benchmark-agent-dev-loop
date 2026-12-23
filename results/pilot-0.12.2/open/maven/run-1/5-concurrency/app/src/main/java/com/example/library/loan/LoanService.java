package com.example.library.loan;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.error.ConflictException;
import com.example.library.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

@Service
public class LoanService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final LoanMapper mapper;
    private final TransactionOperations transaction;
    private final Object borrowLock = new Object();

    LoanService(LoanRepository loans, BookRepository books, LoanMapper mapper, TransactionOperations transaction) {
        this.loans = loans;
        this.books = books;
        this.mapper = mapper;
        this.transaction = transaction;
    }

    /**
     * Books are borrowed one at a time, otherwise concurrent requests could each count the borrower's loans before the
     * others are committed, and exceed the limit together. The lock must therefore be held until after the commit.
     * A lock in this JVM is enough because the in-memory database is not shared with any other process.
     */
    public LoanResponse borrowBook(long bookId, LoanRequest request) {
        synchronized (borrowLock) {
            return transaction.execute(status -> createLoan(bookId, request.borrower()));
        }
    }

    private LoanResponse createLoan(long bookId, String borrower) {
        Book book = books.findById(bookId)
                .orElseThrow(() -> new NotFoundException("Book %d not found".formatted(bookId)));
        if (!book.isAvailable()) {
            throw new ConflictException("Book %d is already on loan".formatted(bookId));
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException("%s already has %d books on loan".formatted(borrower, MAX_LOANS_PER_BORROWER));
        }
        book.setAvailable(false);
        return mapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse returnBook(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan %d not found".formatted(loanId)));
        if (loan.isReturned()) {
            throw new ConflictException("Loan %d is already returned".formatted(loanId));
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return mapper.toResponse(loan);
    }
}
