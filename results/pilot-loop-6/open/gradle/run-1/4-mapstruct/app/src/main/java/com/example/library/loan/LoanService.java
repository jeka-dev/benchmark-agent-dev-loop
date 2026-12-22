package com.example.library.loan;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.error.ConflictException;
import com.example.library.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LoanService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final LoanRepository loans;
    private final BookRepository books;
    private final LoanMapper loanMapper;
    private final BorrowerLocks borrowerLocks;
    private final TransactionTemplate transaction;

    LoanService(LoanRepository loans, BookRepository books, LoanMapper loanMapper,
            BorrowerLocks borrowerLocks, TransactionTemplate transaction) {
        this.loans = loans;
        this.books = books;
        this.loanMapper = loanMapper;
        this.borrowerLocks = borrowerLocks;
        this.transaction = transaction;
    }

    public LoanResponse borrow(Long bookId, CreateLoanRequest request) {
        String borrower = request.borrower();
        // The transaction must commit before the lock is released, hence no @Transactional here.
        return borrowerLocks.withLock(Loan.borrowerKey(borrower),
                () -> transaction.execute(status -> createLoan(bookId, borrower)));
    }

    private LoanResponse createLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerKeyAndReturnedFalse(Loan.borrowerKey(borrower)) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    "Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.setAvailable(false);
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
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
