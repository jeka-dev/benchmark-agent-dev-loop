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

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final TransactionTemplate transaction;

    private final Object borrowingLock = new Object();

    public LibraryService(BookRepository books, LoanRepository loans, PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Adds all the books, or none if one fails. */
    public List<Book> addBooks(List<Book> newBooks) {
        return books.saveAll(newBooks);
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
     * Lends a book, unless the borrower already has the maximum number of books.
     * <p>
     * Loans are created one at a time, each committed before the next starts: otherwise concurrent requests of a
     * borrower could all pass the check, and exceed the limit. A lock in this process is enough, as nothing else
     * accesses its in-memory database.
     */
    @Transactional(propagation = Propagation.NEVER) // the transaction must start and end while holding the lock
    public Loan borrowBook(long bookId, String borrower) {
        synchronized (borrowingLock) {
            return transaction.execute(status -> {
                Book book = getBook(bookId);
                if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
                    throw new ConflictException(
                            borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
                }
                return loans.save(book.lendTo(borrower));
            });
        }
    }

    public Loan returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return loan;
    }

}
