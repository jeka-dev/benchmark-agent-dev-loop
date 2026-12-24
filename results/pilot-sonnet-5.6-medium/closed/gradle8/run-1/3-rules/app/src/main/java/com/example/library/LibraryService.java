package com.example.library;

import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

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
    private final ReentrantLock borrowing = new ReentrantLock();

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
     * Borrows are serialized, and the lock is held until the commit, so that simultaneous requests
     * cannot all pass the loan limit. This relies on a single application instance, which the
     * in-memory database already implies.
     */
    @Transactional(propagation = Propagation.NEVER)
    public Loan borrow(Long bookId, String borrower) {
        borrowing.lock();
        try {
            return transaction.execute(status -> createLoan(bookId, borrower));
        } finally {
            borrowing.unlock();
        }
    }

    private Loan createLoan(Long bookId, String borrower) {
        if (!books.existsById(bookId)) {
            throw notFound("Book", bookId);
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_OPEN_LOANS) {
            throw conflict(borrower + " already has " + MAX_OPEN_LOANS + " books on loan");
        }
        if (books.markBorrowed(bookId) == 0) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        return loans.save(new Loan(getBook(bookId), borrower));
    }

    public Loan returnLoan(Long loanId) {
        if (!loans.existsById(loanId)) {
            throw notFound("Loan", loanId);
        }
        if (loans.markReturned(loanId) == 0) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        Loan loan = loans.findById(loanId).orElseThrow();
        books.markAvailable(loan.getBook().getId());
        return loan;
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
