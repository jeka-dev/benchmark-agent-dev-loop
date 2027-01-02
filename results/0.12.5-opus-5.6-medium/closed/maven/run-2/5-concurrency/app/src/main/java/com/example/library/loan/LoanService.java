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

    private final BookRepository books;
    private final LoanRepository loans;
    private final LoanMapper mapper;
    private final TransactionTemplate transaction;
    private final Object borrowLock = new Object();

    public LoanService(BookRepository books, LoanRepository loans, LoanMapper mapper,
            PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.mapper = mapper;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Borrows are handled one at a time, commit included: otherwise a borrower taking several books at once
     * could exceed the limit, each request counting the loans before the others are committed. A lock in this
     * process is enough because the in-memory database is never shared with another one.
     */
    public LoanResponse borrowBook(Long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> createLoan(bookId, borrower));
        }
    }

    private LoanResponse createLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (loans.countByReturnedFalseAndBorrowerIgnoreCase(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan, the maximum");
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
        loan.markReturned();
        loan.getBook().setAvailable(true);
        return mapper.toResponse(loan);
    }
}
