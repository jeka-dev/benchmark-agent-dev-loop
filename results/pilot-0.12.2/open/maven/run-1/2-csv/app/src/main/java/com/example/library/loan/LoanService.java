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

    LoanService(LoanRepository loans, BookRepository books) {
        this.loans = loans;
        this.books = books;
    }

    public LoanResponse borrowBook(long bookId, LoanRequest request) {
        Book book = books.findById(bookId)
                .orElseThrow(() -> new NotFoundException("Book %d not found".formatted(bookId)));
        if (!book.isAvailable()) {
            throw new ConflictException("Book %d is already on loan".formatted(bookId));
        }
        book.setAvailable(false);
        return LoanResponse.from(loans.save(new Loan(book, request.borrower())));
    }

    public LoanResponse returnBook(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan %d not found".formatted(loanId)));
        if (loan.isReturned()) {
            throw new ConflictException("Loan %d is already returned".formatted(loanId));
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return LoanResponse.from(loan);
    }
}
