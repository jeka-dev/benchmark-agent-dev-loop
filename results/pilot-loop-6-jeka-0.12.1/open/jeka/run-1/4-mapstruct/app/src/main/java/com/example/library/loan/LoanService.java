package com.example.library.loan;

import com.example.library.ConflictException;
import com.example.library.NotFoundException;
import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class LoanService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final BorrowerRepository borrowers;

    private final LoanMapper loanMapper;

    LoanService(BookRepository books, LoanRepository loans, BorrowerRepository borrowers, LoanMapper loanMapper) {
        this.books = books;
        this.loans = loans;
        this.borrowers = borrowers;
        this.loanMapper = loanMapper;
    }

    @Transactional
    public LoanResponse borrow(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        String borrowerKey = Borrower.keyOf(borrower);
        borrowers.createOrLock(borrowerKey);
        if (loans.countByBorrowerKeyAndReturnedFalse(borrowerKey) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.setAvailable(false);
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse giveBack(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return loanMapper.toResponse(loan);
    }

}
