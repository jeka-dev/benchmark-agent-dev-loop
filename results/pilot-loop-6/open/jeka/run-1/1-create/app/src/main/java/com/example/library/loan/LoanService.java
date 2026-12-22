package com.example.library.loan;

import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class LoanService {

    private final BookRepository books;
    private final LoanRepository loans;

    LoanService(BookRepository books, LoanRepository loans) {
        this.books = books;
        this.loans = loans;
    }

    @Transactional
    public LoanResponse borrowBook(long bookId, String borrower) {
        Book book = books.findById(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        return LoanResponse.of(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse returnBook(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return LoanResponse.of(loan);
    }
}
