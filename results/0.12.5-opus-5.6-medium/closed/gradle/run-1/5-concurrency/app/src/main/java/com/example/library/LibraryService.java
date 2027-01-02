package com.example.library;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Transactional
public class LibraryService {

    static final int MAX_ACTIVE_LOANS = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final Object borrowLock = new Object();

    public LibraryService(
            BookRepository books, LoanRepository loans, PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Adds all the books, or none if any of them cannot be saved. */
    public void addBooks(List<Book> newBooks) {
        books.saveAll(newBooks);
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(Long id) {
        return books.findById(id).orElseThrow(() -> bookNotFound(id));
    }

    /**
     * Loans are opened one at a time, commit included: otherwise concurrent requests for different
     * books could each count the borrower's loans before the others are saved, and exceed the limit.
     * A lock in this process is enough because the in-memory database is private to it.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Loan borrowBook(Long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> openLoan(bookId, borrower));
        }
    }

    private Loan openLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> bookNotFound(bookId));
        if (loans.countActiveByBorrowerIgnoringCase(borrower) >= MAX_ACTIVE_LOANS) {
            throw new ConflictException(borrower + " already has " + MAX_ACTIVE_LOANS + " books on loan");
        }
        return loans.save(new Loan(book, borrower));
    }

    public Loan returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.close();
        return loan;
    }

    private static NotFoundException bookNotFound(Long id) {
        return new NotFoundException("Book " + id + " not found");
    }
}
