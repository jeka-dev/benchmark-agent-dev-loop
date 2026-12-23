package org.example.library.loan;

import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import org.example.library.book.Book;
import org.example.library.book.BookRepository;
import org.example.library.error.ConflictException;
import org.example.library.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LoanService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final LoanMapper mapper;
    private final TransactionTemplate transaction;

    /**
     * Held until the commit, so that concurrent requests of a borrower can't exceed the limit together.
     * A lock in memory is enough as the database is in memory too: no other process uses it.
     */
    private final Lock borrowing = new ReentrantLock();

    public LoanService(BookRepository books, LoanRepository loans, LoanMapper mapper,
                       TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.mapper = mapper;
        this.transaction = transaction;
    }

    public LoanResponse borrow(long bookId, String borrower) {
        borrowing.lock();
        try {
            return transaction.execute(status -> createLoan(bookId, borrower));
        } finally {
            borrowing.unlock();
        }
    }

    private LoanResponse createLoan(long bookId, String borrower) {
        Book book = books.findById(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.setAvailable(false);
        return mapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse giveBack(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return mapper.toResponse(loan);
    }
}
