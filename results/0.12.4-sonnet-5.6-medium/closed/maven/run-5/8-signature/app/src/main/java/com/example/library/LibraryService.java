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

    private static final int MAX_OPEN_LOANS = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public LibraryService(BookRepository books, LoanRepository loans, PlatformTransactionManager transactionManager,
            BookMapper bookMapper, LoanMapper loanMapper) {
        this.books = books;
        this.loans = loans;
        this.transaction = new TransactionTemplate(transactionManager);
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    public BookResponse addBook(String title, String author) {
        return bookMapper.toResponse(books.save(new Book(title, author)));
    }

    /** Adds all the books in one transaction: either all are stored or none. */
    public int addBooks(List<CreateBookRequest> requests) {
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return requests.size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return bookMapper.toResponses(books.findAll(Sort.by("id")));
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(bookMapper::toResponse).orElseThrow(() -> notFound("Book", id));
    }

    /**
     * Lends one book at a time, so that concurrent requests cannot take a borrower over the limit.
     * The transaction is opened inside the lock, and so commits before the next request counts.
     * This relies on a single application instance, which the in-memory database implies.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public synchronized LoanResponse borrow(Long bookId, String borrower) {
        return transaction.execute(status -> lend(bookId, borrower));
    }

    private LoanResponse lend(Long bookId, String borrower) {
        if (!books.existsById(bookId)) {
            throw notFound("Book", bookId);
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_OPEN_LOANS) {
            throw conflict("A borrower can have at most " + MAX_OPEN_LOANS + " books on loan");
        }
        if (books.markBorrowed(bookId) == 0) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        Loan loan = loans.save(new Loan(books.getReferenceById(bookId), borrower));
        return loanMapper.toResponse(loan);
    }

    public LoanResponse returnLoan(Long loanId) {
        Long bookId = loans.findById(loanId).orElseThrow(() -> notFound("Loan", loanId))
                .getBook().getId();
        if (loans.markReturned(loanId) == 0) {
            throw conflict("Loan " + loanId + " has already been returned");
        }
        books.markAvailable(bookId);
        // The bulk updates cleared the persistence context, so this reads the updated loan.
        return loanMapper.toResponse(loans.findById(loanId).orElseThrow());
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
