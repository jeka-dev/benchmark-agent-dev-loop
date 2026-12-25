package org.example.library.loan;

import org.example.library.ConflictException;
import org.example.library.NotFoundException;
import org.example.library.book.Book;
import org.example.library.book.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoanService {

    private final BookRepository books;
    private final LoanRepository loans;

    LoanService(BookRepository books, LoanRepository loans) {
        this.books = books;
        this.loans = loans;
    }

    @Transactional
    public Loan borrow(Long bookId, String borrower) {
        Book book = books.findForUpdateById(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        book.setAvailable(false);
        return loans.save(new Loan(book, borrower));
    }

    @Transactional
    public Loan returnLoan(Long loanId) {
        Loan loan = loans.findForUpdateById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return loan;
    }
}
