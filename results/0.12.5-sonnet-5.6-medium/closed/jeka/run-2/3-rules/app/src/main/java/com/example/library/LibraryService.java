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

    static final int MAX_LOANS_PER_BORROWER = 3;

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

    /** Creates all the books in one transaction. */
    public int importBooks(List<BookCsv.Row> rows) {
        books.saveAll(rows.stream().map(row -> new Book(row.title(), row.author())).toList());
        return rows.size();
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
     * Borrows are serialized, so that concurrent ones can't exceed the loan limit. The lock is held until the
     * transaction is committed, hence no transaction may exist before taking it. Valid for a single instance only.
     */
    @Transactional(propagation = Propagation.NEVER)
    public Loan borrow(Long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> createLoan(bookId, borrower));
        }
    }

    private Loan createLoan(Long bookId, String borrower) {
        if (books.markBorrowed(bookId) == 0) {
            throw books.existsById(bookId) ? conflict("Book is already on loan") : notFound("Book", bookId);
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            // Rolls back the transaction: the book stays available
            throw conflict("Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loans.save(new Loan(books.getReferenceById(bookId), borrower));
    }

    public Loan returnLoan(Long loanId) {
        if (loans.markReturned(loanId) == 0) {
            throw loans.existsById(loanId) ? conflict("Loan is already returned") : notFound("Loan", loanId);
        }
        Loan loan = loans.findById(loanId).orElseThrow();
        books.markAvailable(loan.getBook().getId());
        return loan;
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
