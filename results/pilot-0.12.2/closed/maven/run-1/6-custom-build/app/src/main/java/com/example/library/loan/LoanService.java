package com.example.library.loan;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.error.ConflictException;
import com.example.library.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LoanService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final LoanMapper mapper;
    private final TransactionTemplate transaction;
    private final Object borrowLock = new Object();

    public LoanService(LoanRepository loans, BookRepository books, LoanMapper mapper,
            PlatformTransactionManager transactionManager) {
        this.loans = loans;
        this.books = books;
        this.mapper = mapper;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Borrows one at a time, so that concurrent requests cannot exceed the limit per borrower. The lock
     * is held until after the commit, hence the explicit transaction. A lock in this process is enough
     * because the in-memory database is not shared with any other.
     */
    public LoanResponse borrow(Long bookId, LoanRequest request) {
        synchronized (borrowLock) {
            return transaction.execute(status -> createLoan(bookId, request.borrower()));
        }
    }

    private LoanResponse createLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (loans.countByBorrowerKeyAndReturnedFalse(Loan.borrowerKey(borrower)) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    "The borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return mapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.close();
        return mapper.toResponse(loan);
    }
}
