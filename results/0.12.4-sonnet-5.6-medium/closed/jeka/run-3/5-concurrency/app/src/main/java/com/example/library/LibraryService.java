package com.example.library;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final BookMapper bookMapper;

    private final LoanMapper loanMapper;

    private final TransactionTemplate transaction;

    private final Object borrowLock = new Object();

    public LibraryService(BookRepository books, LoanRepository loans, BookMapper bookMapper, LoanMapper loanMapper,
                          PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /** Creates all the books in a single transaction and returns their number. */
    public int importBooks(List<BookCsv.Row> rows) {
        return books.saveAll(rows.stream().map(row -> new Book(row.title(), row.author())).toList()).size();
    }

    public BookResponse addBook(String title, String author) {
        return bookMapper.toResponse(books.save(new Book(title, author)));
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(bookMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(bookMapper::toResponse).orElseThrow(() -> notFound("Book", id));
    }

    /**
     * Borrowing is serialized, so that concurrent requests can't all pass the checks before any of them commits.
     * The transaction is started inside the lock, to commit before the lock is released. A lock local to this
     * process is enough, as the in-memory database is local to it too.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LoanResponse borrow(Long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> lend(bookId, borrower));
        }
    }

    private LoanResponse lend(Long bookId, String borrower) {
        Book book = books.findById(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw conflict(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.setAvailable(false);
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findForUpdate(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().setAvailable(true);
        return loanMapper.toResponse(loan);
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
