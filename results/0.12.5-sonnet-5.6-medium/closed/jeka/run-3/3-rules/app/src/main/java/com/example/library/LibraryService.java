package com.example.library;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class LibraryService {

    private static final int MAX_OPEN_LOANS = 3;

    private final BookRepository books;
    private final LoanRepository loans;

    private final TransactionTemplate transaction;

    public LibraryService(BookRepository books, LoanRepository loans, PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    public int addBooks(List<BookCsv.Row> rows) {
        rows.forEach(row -> addBook(row.title(), row.author()));
        return rows.size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(Long id) {
        return books.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Unknown book: " + id));
    }

    /**
     * Loans are granted one at a time, so that concurrent requests cannot exceed the limit of a borrower. The lock
     * must be held until the commit, hence the explicit transaction. This is enough for a single instance only.
     */
    @Transactional(propagation = Propagation.NEVER)
    public synchronized Loan borrow(Long bookId, String borrower) {
        return transaction.execute(status -> grantLoan(bookId, borrower));
    }

    private Loan grantLoan(Long bookId, String borrower) {
        if (books.markBorrowed(bookId) == 0) {
            getBook(bookId); // 404 if the book does not exist
            throw new ResponseStatusException(CONFLICT, "Book already on loan: " + bookId);
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_OPEN_LOANS) {
            // The exception rolls back the transaction: the book stays available
            throw new ResponseStatusException(CONFLICT, "Borrower already has " + MAX_OPEN_LOANS + " books on loan");
        }
        return loans.save(new Loan(getBook(bookId), borrower));
    }

    public Loan returnLoan(Long loanId) {
        boolean closed = loans.markReturned(loanId) == 1;
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Unknown loan: " + loanId));
        if (!closed) {
            throw new ResponseStatusException(CONFLICT, "Loan already returned: " + loanId);
        }
        Long bookId = loan.getBook().getId();
        books.markAvailable(bookId);
        return loan;
    }
}
