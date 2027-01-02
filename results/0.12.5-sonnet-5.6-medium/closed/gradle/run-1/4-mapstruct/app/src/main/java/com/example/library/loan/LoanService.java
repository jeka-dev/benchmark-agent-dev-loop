package com.example.library.loan;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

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
     * Borrowing is serialized, so that concurrent requests can neither borrow the same book twice nor exceed
     * the loan limit. The lock is held until the transaction has committed. This relies on there being a
     * single application instance, which is a given with an in-memory database.
     */
    public synchronized LoanResponse borrow(Long bookId, String borrower) {
        return transaction.execute(status -> {
            Book book = books.findById(bookId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Book not found"));
            if (!book.isAvailable()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Book is already on loan");
            }
            if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
            }
            book.markBorrowed();
            return mapper.toResponse(loans.save(new Loan(book, borrower)));
        });
    }

    @Transactional
    public LoanResponse giveBack(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan not found"));
        if (loan.isReturned()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Loan is already returned");
        }
        loan.markReturned();
        loan.getBook().markReturned();
        return mapper.toResponse(loan);
    }
}
