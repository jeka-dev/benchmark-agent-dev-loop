package org.example.library.loan;

import org.example.library.NotFoundException;
import org.example.library.book.BookService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class LoanService {

    private final LoanRepository loans;
    private final BookService bookService;

    public LoanService(LoanRepository loans, BookService bookService) {
        this.loans = loans;
        this.bookService = bookService;
    }

    public Loan borrow(long bookId, String borrower) {
        return loans.save(new Loan(bookService.get(bookId), borrower));
    }

    public Loan giveBack(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return loan;
    }
}
