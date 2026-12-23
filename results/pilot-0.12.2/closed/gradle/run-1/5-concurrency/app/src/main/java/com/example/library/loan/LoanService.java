package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LoanService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final LoanMapper loanMapper;
    private final TransactionTemplate transaction;

    public LoanService(
            LoanRepository loans, BookRepository books, LoanMapper loanMapper, TransactionTemplate transaction) {
        this.loans = loans;
        this.books = books;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    /**
     * Borrows are handled one at a time: otherwise, simultaneous requests for different books could each see
     * room for one more loan and together exceed the borrower's limit. The transaction is run inside the method,
     * rather than with {@code @Transactional}, so that it is committed before the next borrow starts.
     *
     * <p>This is enough because the in-memory database belongs to this process. With a database shared by several
     * instances, the borrower would have to be locked in the database instead.
     */
    public synchronized LoanResponse borrowBook(Long bookId, String borrower) {
        return transaction.execute(status -> {
            Book book = books.findByIdForUpdate(bookId)
                    .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
            if (!book.isAvailable()) {
                throw new ConflictException("Book " + bookId + " is already on loan");
            }
            if (loans.countCurrentLoans(borrower) >= MAX_LOANS_PER_BORROWER) {
                throw new ConflictException(
                        borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
            }
            book.setAvailable(false);
            return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
        });
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " has already been returned");
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return loanMapper.toResponse(loan);
    }
}
