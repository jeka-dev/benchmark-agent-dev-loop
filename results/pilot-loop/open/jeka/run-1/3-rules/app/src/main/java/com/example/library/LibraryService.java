package com.example.library;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.util.List;

@Service
public class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final TransactionOperations transaction;

    private final Object borrowLock = new Object();

    public LibraryService(BookRepository books, LoanRepository loans, TransactionOperations transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    @Transactional
    public Book createBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Saves all the books in a single transaction: either all of them are created, or none. */
    @Transactional
    public int importBooks(List<Book> newBooks) {
        return books.saveAll(newBooks).size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> bookNotFound(id));
    }

    /**
     * Borrows are processed one at a time, otherwise concurrent requests for different books could exceed the limit of
     * a borrower. The lock must be held until the commit, hence the explicit transaction instead of an annotation. A
     * JVM lock is enough because the in-memory database is only used by this process.
     */
    public Loan borrowBook(long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> doBorrowBook(bookId, borrower));
        }
    }

    private Loan doBorrowBook(long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> bookNotFound(bookId));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (loans.countCurrentLoans(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException("The borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.setAvailable(false);
        return loans.save(new Loan(book, borrower));
    }

    @Transactional
    public Loan returnLoan(long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().setAvailable(true);
        return loan;
    }

    private static NotFoundException bookNotFound(long id) {
        return new NotFoundException("Book " + id + " not found");
    }

}
