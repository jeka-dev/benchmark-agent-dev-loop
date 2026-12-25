package com.example.library;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;
    private final TransactionTemplate transaction;

    /**
     * Borrowing checks the book and the borrower's other loans before writing, so borrows run one at a time.
     * This is enough for a single application instance, which the in-memory database implies.
     */
    private final Object borrowLock = new Object();

    public LibraryService(
            BookRepository books,
            LoanRepository loans,
            BookMapper bookMapper,
            LoanMapper loanMapper,
            TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    @Transactional
    public BookResponse addBook(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** All books are saved in one transaction: either every one is created or none is. */
    @Transactional
    public int importBooks(List<BookRequest> requests) {
        List<Book> imported = requests.stream().map(r -> new Book(r.title(), r.author())).toList();
        return books.saveAll(imported).size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return bookMapper.toResponses(books.findAll(Sort.by("id")));
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(bookMapper::toResponse).orElseThrow(() -> notFound("Book", id));
    }

    /** Not {@code @Transactional}: the transaction must commit before the lock is released. */
    public LoanResponse borrowBook(Long bookId, LoanRequest request) {
        synchronized (borrowLock) {
            return transaction.execute(status -> createLoan(bookId, request.borrower()));
        }
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        return loanMapper.toResponse(loan);
    }

    private LoanResponse createLoan(Long bookId, String borrower) {
        Book book = books.findById(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw conflict("Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.markBorrowed();
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
