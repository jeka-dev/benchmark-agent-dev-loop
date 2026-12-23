package org.example.library;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

@Service
public class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionOperations transaction;

    /**
     * Makes borrowing one at a time, so that concurrent requests can't exceed the limit of loans per borrower.
     * A lock in the JVM is enough because the database is in the memory of this same JVM.
     */
    private final Lock borrowing = new ReentrantLock();

    public LibraryService(BookRepository books, LoanRepository loans, TransactionOperations transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    @Transactional
    public Book createBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Creates all the books, or none if one fails. */
    @Transactional
    public void importBooks(List<Book> newBooks) {
        books.saveAll(newBooks);
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(long id) {
        return findBook(id);
    }

    /** Not annotated with {@code @Transactional}: the transaction must be committed before releasing the lock. */
    public Loan borrowBook(long bookId, String borrower) {
        borrowing.lock();
        try {
            return transaction.execute(status -> {
                Book book = findBook(bookId);
                if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
                    throw new ConflictException(
                            borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
                }
                return loans.save(new Loan(book, borrower));
            });
        } finally {
            borrowing.unlock();
        }
    }

    @Transactional
    public Loan returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return loan;
    }

    private Book findBook(long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

}
