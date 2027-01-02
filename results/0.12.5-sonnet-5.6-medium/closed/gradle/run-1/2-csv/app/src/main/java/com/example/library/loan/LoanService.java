package com.example.library.loan;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoanService {

    private final BookRepository books;
    private final LoanRepository loans;

    public LoanService(BookRepository books, LoanRepository loans) {
        this.books = books;
        this.loans = loans;
    }

    @Transactional
    public LoanResponse borrow(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Book not found"));
        if (!book.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Book is already on loan");
        }
        book.markBorrowed();
        return LoanResponse.from(loans.save(new Loan(book, borrower)));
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
        return LoanResponse.from(loan);
    }
}
