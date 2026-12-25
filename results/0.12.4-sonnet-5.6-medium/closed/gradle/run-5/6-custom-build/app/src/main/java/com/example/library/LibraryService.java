package com.example.library;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class LibraryService {

    private static final int MAX_OPEN_LOANS = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;

    public LibraryService(BookRepository books, LoanRepository loans, PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    public int addBooks(List<Book> newBooks) {
        return books.saveAll(newBooks).size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(Long id) {
        return books.findById(id).orElseThrow(() -> notFound("Book", id));
    }

    /**
     * Borrows one at a time: otherwise concurrent requests could all pass the loan limit check. The transaction is
     * started inside the lock, so that it is committed before the next request counts the loans. This is enough for a
     * single application instance, which the in-memory database implies.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public synchronized Loan borrow(Long bookId, String borrower) {
        return transaction.execute(status -> createLoan(bookId, borrower));
    }

    private Loan createLoan(Long bookId, String borrower) {
        if (!books.existsById(bookId)) {
            throw notFound("Book", bookId);
        }
        if (books.markBorrowed(bookId) == 0) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_OPEN_LOANS) {
            // Rolls back the claim on the book.
            throw conflict(borrower + " already has " + MAX_OPEN_LOANS + " books on loan");
        }
        return loans.save(new Loan(bookId, borrower));
    }

    public Loan returnLoan(Long loanId) {
        if (!loans.existsById(loanId)) {
            throw notFound("Loan", loanId);
        }
        if (loans.markReturned(loanId) == 0) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        Loan loan = loans.findById(loanId).orElseThrow();
        books.markAvailable(loan.getBookId());
        return loan;
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
