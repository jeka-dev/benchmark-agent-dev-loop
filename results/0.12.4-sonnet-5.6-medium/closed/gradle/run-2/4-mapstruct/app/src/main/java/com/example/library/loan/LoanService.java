package com.example.library.loan;

import com.example.library.book.BookRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoanService {

    static final int MAX_OPEN_LOANS = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final TransactionTemplate transaction;
    private final LoanMapper mapper;

    public LoanService(LoanRepository loans, BookRepository books, TransactionTemplate transaction,
            LoanMapper mapper) {
        this.loans = loans;
        this.books = books;
        this.transaction = transaction;
        this.mapper = mapper;
    }

    /**
     * Borrowing is serialized: otherwise simultaneous requests could all count the borrower's loans before any of
     * them is saved, and exceed the limit. The lock is held until the transaction has committed. It only covers one
     * application instance, which is all there can be with an in-memory database.
     */
    public synchronized LoanResponse borrow(Long bookId, String borrower) {
        return transaction.execute(status -> {
            if (!books.existsById(bookId)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Book not found: " + bookId);
            }
            if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_OPEN_LOANS) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Borrower already has " + MAX_OPEN_LOANS + " books on loan");
            }
            if (books.markBorrowed(bookId) == 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Book is already on loan: " + bookId);
            }
            Loan loan = loans.save(new Loan(books.getReferenceById(bookId), borrower));
            return mapper.toResponse(loan);
        });
    }

    @Transactional
    public LoanResponse giveBack(Long loanId) {
        int updated = loans.markReturned(loanId);
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan not found: " + loanId));
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Loan is already returned: " + loanId);
        }
        LoanResponse response = mapper.toResponse(loan);
        books.markAvailable(response.bookId());
        return response;
    }
}
