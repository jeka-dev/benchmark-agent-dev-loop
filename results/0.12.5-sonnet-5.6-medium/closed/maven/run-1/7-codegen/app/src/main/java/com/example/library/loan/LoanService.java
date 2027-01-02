package com.example.library.loan;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.error.ConflictException;
import com.example.library.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LoanService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final LoanMapper mapper;

    public LoanService(BookRepository books, LoanRepository loans, TransactionTemplate transaction,
            LoanMapper mapper) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
        this.mapper = mapper;
    }

    /**
     * Borrows are processed one at a time: both rules depend on what earlier borrows have committed,
     * so the lock has to be held until the transaction is over. This is enough for a single instance,
     * which is all an in-memory database allows.
     */
    public synchronized LoanResponse borrow(Long bookId, String borrower) {
        return transaction.execute(status -> {
            Book book = books.findById(bookId)
                    .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
            if (!book.isAvailable()) {
                throw new ConflictException("Book " + bookId + " is already on loan");
            }
            if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
                throw new ConflictException(
                        "The borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
            }
            book.markBorrowed();
            return mapper.toResponse(loans.save(new Loan(book, borrower)));
        });
    }

    @Transactional
    public LoanResponse giveBack(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().markReturned();
        return mapper.toResponse(loan);
    }
}
