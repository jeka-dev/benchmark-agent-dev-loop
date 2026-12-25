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

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final LoanMapper mapper;
    private final TransactionOperations transaction;

    /**
     * Serializes borrowing, so that parallel requests for different books cannot exceed the limit
     * per borrower. A JVM lock is enough because the in-memory database belongs to this process;
     * a database shared between instances would need a database lock instead.
     */
    private final Lock borrowing = new ReentrantLock();

    LoanService(
            LoanRepository loans, BookRepository books, LoanMapper mapper, TransactionOperations transaction) {
        this.loans = loans;
        this.books = books;
        this.mapper = mapper;
        this.transaction = transaction;
    }

    public LoanResponse borrowBook(Long bookId, LoanRequest request) {
        borrowing.lock();
        try {
            // The transaction must commit before the lock is released, hence no @Transactional here.
            return transaction.execute(status -> openLoan(bookId, request.borrower()));
        } finally {
            borrowing.unlock();
        }
    }

    private LoanResponse openLoan(Long bookId, String borrower) {
        Book book = books.findForUpdateById(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    "%s already has %d books on loan".formatted(borrower, MAX_LOANS_PER_BORROWER));
        }
        return mapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse returnBook(Long loanId) {
        Loan loan = loans.findForUpdateById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return mapper.toResponse(loan);
    }
}
