package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LoanService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final LoanMapper loanMapper;
    private final TransactionTemplate transaction;

    /**
     * Held until the commit, so that concurrent requests can't exceed the limit of a borrower. A lock of this JVM is
     * enough as long as the database is in memory, hence not shared with other instances of the application.
     */
    private final Object borrowLock = new Object();

    public LoanService(BookRepository books, LoanRepository loans, LoanMapper loanMapper,
                       TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    public LoanResponse borrow(Long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> doBorrow(bookId, borrower));
        }
    }

    private LoanResponse doBorrow(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (loans.countByReturnedFalseAndBorrowerIgnoreCase(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException("Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse giveBack(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return loanMapper.toResponse(loan);
    }

}
