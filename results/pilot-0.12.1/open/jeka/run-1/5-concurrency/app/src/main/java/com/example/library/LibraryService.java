package com.example.library;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

@Service
@Transactional
public class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final TransactionOperations transaction;

    private final Object lendingLock = new Object();

    public LibraryService(BookRepository books, LoanRepository loans, TransactionOperations transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Adds all the books, or none if one fails. */
    public void addBooks(List<Book> newBooks) {
        books.saveAll(newBooks);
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
     * Lends a book. Loans are made one at a time, each committed before the next one starts: otherwise, concurrent
     * requests could count the loans of a borrower before any is saved, and exceed the limit. A lock in this process is
     * enough as the database is in memory; a database shared by several instances would need a database lock.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Loan borrowBook(long bookId, String borrower) {
        synchronized (lendingLock) {
            return transaction.execute(status -> lend(bookId, borrower));
        }
    }

    private Loan lend(long bookId, String borrower) {
        Loan loan = new Loan(getBook(bookId), borrower);
        if (loans.countByBorrowerKeyAndReturnedFalse(Loan.borrowerKey(borrower)) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loans.save(loan);
    }

    public Loan returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return loan;
    }

}
