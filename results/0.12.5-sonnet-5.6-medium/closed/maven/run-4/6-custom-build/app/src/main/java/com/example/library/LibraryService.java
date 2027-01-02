package com.example.library;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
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
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction,
            BookMapper bookMapper, LoanMapper loanMapper) {
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
        this.books = books;
        this.loans = loans;
    }

    public BookResponse addBook(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return bookMapper.toResponses(books.findAll(Sort.by("id")));
    }

    /** Saves all the books in one transaction: either all are created or none. */
    public int importBooks(List<BookRequest> requests) {
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return requests.size();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(bookMapper::toResponse).orElseThrow(() -> notFound("Book", id));
    }

    /**
     * Borrowing is serialized, so that concurrent requests can neither lend a book twice nor take a borrower
     * over the limit. The lock must be released only after the commit, hence the explicit transaction.
     * This relies on a single application instance, which the in-memory database implies.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public synchronized LoanResponse borrow(Long bookId, LoanRequest request) {
        return transaction.execute(status -> lend(bookId, request.borrower()));
    }

    private LoanResponse lend(Long bookId, String borrower) {
        Book book = books.findById(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerKeyAndReturnedFalse(Loan.keyOf(borrower)) >= MAX_LOANS_PER_BORROWER) {
            throw conflict(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.markBorrowed();
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " has already been returned");
        }
        loan.markReturned();
        loan.getBook().markReturned();
        return loanMapper.toResponse(loan);
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
