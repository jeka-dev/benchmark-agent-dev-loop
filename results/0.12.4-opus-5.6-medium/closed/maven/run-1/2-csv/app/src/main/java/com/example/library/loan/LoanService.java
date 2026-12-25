package com.example.library.loan;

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

    LoanService(LoanRepository loans, BookRepository books) {
        this.loans = loans;
        this.books = books;
    }

    public LoanResponse borrowBook(Long bookId, LoanRequest request) {
        Book book = books.findForUpdateById(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        return LoanResponse.from(loans.save(new Loan(book, request.borrower())));
    }

    public LoanResponse returnBook(Long loanId) {
        Loan loan = loans.findForUpdateById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return LoanResponse.from(loan);
    }
}
