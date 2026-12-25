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

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final Object borrowLock = new Object();
    private final BookRepository books;
    private final LoanRepository loans;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;
    private final TransactionTemplate transaction;

    public LibraryService(BookRepository books, LoanRepository loans,
            BookMapper bookMapper, LoanMapper loanMapper, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    public BookResponse createBook(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books, or none if one of them cannot be saved. */
    public ImportResponse importBooks(List<BookRequest> requests) {
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return new ImportResponse(requests.size());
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
     * Loans are opened one at a time, each committed before the next one starts: otherwise concurrent
     * loans of different books could each miss the others when counting the borrower's loans.
     * The lock is enough because the in-memory database is private to this process.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LoanResponse borrowBook(Long bookId, LoanRequest request) {
        synchronized (borrowLock) {
            return transaction.execute(status -> openLoan(bookId, request.borrower()));
        }
    }

    private LoanResponse openLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        if (loans.countByReturnedFalseAndBorrowerIgnoreCase(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw conflict(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        loan.close();
        return loanMapper.toResponse(loan);
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
