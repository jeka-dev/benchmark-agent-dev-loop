package com.example.library.loan;

import com.example.library.book.BookRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class LoanService {

    private final LoanRepository loans;
    private final BookRepository books;

    public LoanService(LoanRepository loans, BookRepository books) {
        this.loans = loans;
        this.books = books;
    }

    public LoanResponse borrow(Long bookId, String borrower) {
        if (!books.existsById(bookId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Book not found: " + bookId);
        }
        if (books.markBorrowed(bookId) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Book is already on loan: " + bookId);
        }
        Loan loan = loans.save(new Loan(books.getReferenceById(bookId), borrower));
        return LoanResponse.from(loan);
    }

    public LoanResponse giveBack(Long loanId) {
        int updated = loans.markReturned(loanId);
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan not found: " + loanId));
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Loan is already returned: " + loanId);
        }
        LoanResponse response = LoanResponse.from(loan);
        books.markAvailable(response.bookId());
        return response;
    }
}
