package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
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
                .orElseThrow(() -> new NotFoundException("Book %d not found".formatted(bookId)));
        if (!book.isAvailable()) {
            throw new ConflictException("Book %d is already on loan".formatted(bookId));
        }
        book.setAvailable(false);
        return LoanResponse.from(loans.save(new Loan(book, request.borrower())));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan %d not found".formatted(loanId)));
        if (loan.isReturned()) {
            throw new ConflictException("Loan %d is already returned".formatted(loanId));
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return LoanResponse.from(loan);
    }
}
