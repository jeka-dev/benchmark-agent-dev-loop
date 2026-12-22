package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class LoanService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final LoanMapper loanMapper;

    private final TransactionTemplate transaction;

    private final Object borrowLock = new Object();

    LoanService(BookRepository books, LoanRepository loans, LoanMapper loanMapper,
            PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.loanMapper = loanMapper;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Borrows one book at a time, otherwise concurrent requests could exceed the limit: each would count the loans
     * without seeing the others. The lock is held until the commit, which {@code @Transactional} would not allow.
     * A JVM lock is enough because the in-memory database is private to this process.
     */
    public LoanResponse borrow(long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> doBorrow(bookId, borrower));
        }
    }

    private LoanResponse doBorrow(long bookId, String borrower) {
        Book book = books.findById(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse giveBack(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.close();
        return loanMapper.toResponse(loan);
    }

}
