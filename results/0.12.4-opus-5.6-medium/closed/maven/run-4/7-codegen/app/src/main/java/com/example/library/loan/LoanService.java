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

    private final BookRepository books;
    private final LoanRepository loans;
    private final LoanMapper mapper;
    private final TransactionOperations transaction;

    public LoanService(
            BookRepository books, LoanRepository loans, LoanMapper mapper, TransactionOperations transaction) {
        this.books = books;
        this.loans = loans;
        this.mapper = mapper;
        this.transaction = transaction;
    }

    /**
     * Synchronized around the whole transaction, commit included, so that concurrent requests cannot
     * exceed the loan limit. This is enough because the in-memory database is private to this process;
     * a database shared by several instances would need a lock per borrower in the database instead.
     */
    public synchronized LoanResponse borrow(Long bookId, LoanRequest request) {
        return transaction.execute(status -> doBorrow(bookId, request.borrower()));
    }

    private LoanResponse doBorrow(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerKeyAndReturnedFalse(Loan.borrowerKey(borrower)) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    "Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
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
