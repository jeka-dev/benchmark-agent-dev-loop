package com.example.library;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LibraryService {

    private static final int MAX_OPEN_LOANS = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;

    public LibraryService(BookRepository books, LoanRepository loans,
            PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Transactional
    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Saves all the books in one transaction and returns how many there were. */
    @Transactional
    public int addBooks(List<Book> newBooks) {
        return books.saveAll(newBooks).size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(Long id) {
        return books.findById(id).orElseThrow(() -> notFound("Book"));
    }

    /**
     * Synchronized around the whole transaction, so that simultaneous requests cannot both pass
     * the loan limit: each one counts only after the previous one has committed. This relies on
     * there being a single application instance, which the in-memory database implies.
     */
    public synchronized Loan borrow(Long bookId, String borrower) {
        return transaction.execute(status -> {
            if (books.markBorrowed(bookId) == 0) {
                throw books.existsById(bookId) ? conflict("Book is already on loan") : notFound("Book");
            }
            // Throwing rolls the transaction back, which releases the book again.
            if (loans.countByBorrowerKeyAndReturnedFalse(Loan.keyOf(borrower)) >= MAX_OPEN_LOANS) {
                throw conflict("Borrower already has " + MAX_OPEN_LOANS + " books on loan");
            }
            return loans.save(new Loan(getBook(bookId), borrower));
        });
    }

    @Transactional
    public Loan returnLoan(Long loanId) {
        if (loans.markReturned(loanId) == 0) {
            throw loans.existsById(loanId) ? conflict("Loan is already returned") : notFound("Loan");
        }
        Loan loan = loans.findById(loanId).orElseThrow(() -> notFound("Loan"));
        Long bookId = loan.getBook().getId();
        books.markAvailable(bookId);
        return loan;
    }

    private static ResponseStatusException notFound(String what) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
