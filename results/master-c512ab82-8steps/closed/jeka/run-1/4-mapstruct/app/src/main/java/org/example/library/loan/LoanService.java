package org.example.library.loan;

import org.example.library.ConflictException;
import org.example.library.NotFoundException;
import org.example.library.book.Book;
import org.example.library.book.BookService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LoanService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final LoanRepository loans;
    private final BookService bookService;
    private final TransactionTemplate transaction;

    public LoanService(LoanRepository loans, BookService bookService, TransactionTemplate transaction) {
        this.loans = loans;
        this.bookService = bookService;
        this.transaction = transaction;
    }

    /**
     * Synchronized until the commit, hence no {@code @Transactional}: otherwise simultaneous requests of a borrower
     * would not see each other's loans, and could exceed the limit. This is enough as the database is in memory, so
     * used by this process only.
     */
    public synchronized Loan borrow(long bookId, String borrower) {
        return transaction.execute(status -> {
            Book book = bookService.get(bookId);
            if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
                throw new ConflictException(
                        borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
            }
            return loans.save(new Loan(book, borrower));
        });
    }

    @Transactional
    public Loan giveBack(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return loan;
    }
}
