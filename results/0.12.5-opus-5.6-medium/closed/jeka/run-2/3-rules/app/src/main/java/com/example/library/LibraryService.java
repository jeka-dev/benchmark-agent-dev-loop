package com.example.library;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

@Service
public class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final Object borrowLock = new Object();

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    @Transactional
    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Adds all the books, or none of them if it fails. */
    @Transactional
    public void addBooks(List<Book> newBooks) {
        books.saveAll(newBooks);
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Unknown book " + id));
    }

    /**
     * Borrowings run one at a time, so that concurrent ones can't exceed the limit of a borrower. The lock must be
     * held until the commit, hence the explicit transaction. It is enough as the in-memory database is not shared
     * with other instances of the application.
     */
    public Loan borrowBook(long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> {
                Book book = books.findByIdForUpdate(bookId)
                        .orElseThrow(() -> new NotFoundException("Unknown book " + bookId));
                if (loans.countByReturnedFalseAndBorrowerIgnoreCase(borrower) >= MAX_LOANS_PER_BORROWER) {
                    throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
                }
                return loans.save(new Loan(book, borrower));
            });
        }
    }

    @Transactional
    public Loan returnLoan(long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Unknown loan " + loanId));
        loan.markReturned();
        return loan;
    }
}
