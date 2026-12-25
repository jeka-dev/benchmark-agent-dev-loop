package com.example.library;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final Lock borrowing = new ReentrantLock();

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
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
     * Loans are made one at a time, so that concurrent requests can neither lend one book twice nor
     * take a borrower over the limit. The lock is held until the transaction has committed. An
     * in-process lock is enough because the in-memory database belongs to this process alone.
     */
    @Transactional(propagation = Propagation.NEVER)
    public Loan borrow(Long bookId, String borrower) {
        borrowing.lock();
        try {
            return transaction.execute(status -> lend(bookId, borrower));
        } finally {
            borrowing.unlock();
        }
    }

    private Loan lend(Long bookId, String borrower) {
        Book book = books.findById(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw conflict("The borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.markBorrowed();
        return loans.save(new Loan(book, borrower));
    }

    public Loan returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().markReturned();
        return loan;
    }

    private static ResponseStatusException notFound(String what, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
