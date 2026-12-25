package com.example.library;

import java.util.List;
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

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final Object borrowLock = new Object();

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
        return books.findById(id).orElseThrow(() -> notFound("Book"));
    }

    /**
     * Borrows are processed one at a time, so that concurrent requests can neither take the same book
     * nor exceed the borrower's limit. The lock is held until after the commit, which is why the
     * transaction is started here. This relies on a single application instance, as the database does.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Loan borrow(Long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> {
                Book book = books.findById(bookId).orElseThrow(() -> notFound("Book"));
                if (!book.isAvailable()) {
                    throw conflict("Book is already on loan");
                }
                if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
                    throw conflict("Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
                }
                book.markBorrowed();
                return loans.save(new Loan(book, borrower));
            });
        }
    }

    public Loan returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> notFound("Loan"));
        if (loan.isReturned()) {
            throw conflict("Loan is already returned");
        }
        loan.markReturned();
        loan.getBook().markReturned();
        return loan;
    }

    private static ResponseStatusException notFound(String what) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
