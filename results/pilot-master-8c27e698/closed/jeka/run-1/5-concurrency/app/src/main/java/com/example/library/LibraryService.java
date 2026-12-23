package com.example.library;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final TransactionOperations transaction;

    private final Lock borrowLock = new ReentrantLock();

    public LibraryService(BookRepository books, LoanRepository loans, TransactionOperations transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    @Transactional
    public Book createBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Creates all the books, or none of them if one cannot be created. */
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
        return books.findById(id).orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    /**
     * Borrows are handled one at a time: otherwise, simultaneous requests of a borrower for different books could each
     * count the loans before the others are saved, and exceed the limit. The lock is held until the transaction is
     * committed, hence no @Transactional here. The database lives in this process, so a lock in memory is enough.
     */
    public Loan borrowBook(long bookId, String borrower) {
        borrowLock.lock();
        try {
            return transaction.execute(status -> doBorrowBook(bookId, borrower));
        } finally {
            borrowLock.unlock();
        }
    }

    private Loan doBorrowBook(long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Book " + bookId + " not found"));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (loans.countByReturnedFalseAndBorrowerIgnoreCase(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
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
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return loan;
    }

}
