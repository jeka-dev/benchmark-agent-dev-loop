package com.example.library;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    // Borrowings are processed one at a time: neither the availability of a book nor the number of loans of a
    // borrower can change between the check and the commit. Enough for a single instance with its own database.
    private final Lock borrowLock = new ReentrantLock();

    public LibraryService(BookRepository books, LoanRepository loans) {
        this.books = books;
        this.loans = loans;
    }

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** All the books are created, or none of them. */
    public int addBooks(List<BookCsv.Row> rows) {
        books.saveAll(rows.stream().map(row -> new Book(row.title(), row.author())).toList());
        return rows.size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> notFound("book", id));
    }

    public Loan borrow(long bookId, String borrower) {
        lockUntilTransactionEnd(borrowLock);
        Book book = books.findById(bookId).orElseThrow(() -> notFound("book", bookId));
        if (!book.isAvailable()) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw conflict(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.markBorrowed();
        return loans.save(new Loan(book, borrower));
    }

    public Loan returnLoan(long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> notFound("loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().markReturned();
        return loan;
    }

    /** Releases the lock after the commit or the rollback, not when the method returns. */
    private static void lockUntilTransactionEnd(Lock lock) {
        lock.lock();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                lock.unlock();
            }
        });
    }

    private static ResponseStatusException notFound(String what, long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown " + what + " " + id);
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
