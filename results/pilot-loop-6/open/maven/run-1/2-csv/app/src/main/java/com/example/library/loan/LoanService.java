package com.example.library.loan;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.error.ConflictException;
import com.example.library.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class LoanService {

    private final LoanRepository loans;
    private final BookRepository books;

    public LoanService(LoanRepository loans, BookRepository books) {
        this.loans = loans;
        this.books = books;
    }

    public LoanResponse borrow(Long bookId, CreateLoanRequest request) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        book.setAvailable(false);
        return LoanResponse.from(loans.save(new Loan(book, request.borrower())));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " has already been returned");
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return LoanResponse.from(loan);
    }
}
