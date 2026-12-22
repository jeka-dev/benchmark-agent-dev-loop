package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Service
class LoanService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final LoanMapper loanMapper;
    private final TransactionTemplate transaction;

    /**
     * Held until the commit, so that concurrent requests of a borrower can't all see room for one more loan.
     * A JVM lock is enough as the database lives in this process: use a database lock if it becomes shared.
     */
    private final Lock borrowLock = new ReentrantLock();

    LoanService(BookRepository books, LoanRepository loans, LoanMapper loanMapper,
                TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    public LoanResponse borrowBook(long bookId, String borrower) {
        borrowLock.lock();
        try {
            return transaction.execute(status -> createLoan(bookId, borrower));
        } finally {
            borrowLock.unlock();
        }
    }

    private LoanResponse createLoan(long bookId, String borrower) {
        Book book = books.findById(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse returnBook(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return loanMapper.toResponse(loan);
    }
}
