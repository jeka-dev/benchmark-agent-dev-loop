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

    public LibraryService(BookRepository books, LoanRepository loans,
                          PlatformTransactionManager transactionManager,
                          BookMapper bookMapper, LoanMapper loanMapper) {
        this.books = books;
        this.loans = loans;
        this.transaction = new TransactionTemplate(transactionManager);
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    public BookResponse addBook(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** Saves all the books in one transaction. */
    public int addBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList()).size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return bookMapper.toResponses(books.findAll(Sort.by("id")));
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(bookMapper::toResponse).orElseThrow(() -> notFound("Book"));
    }

    /**
     * Borrowing is serialized so that concurrent requests cannot take a borrower over the limit.
     * The transaction starts and commits inside the lock. This is enough for a single instance,
     * which is all an in-memory database allows.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public synchronized LoanResponse borrow(Long bookId, LoanRequest request) {
        return transaction.execute(status -> {
            if (books.markBorrowed(bookId) == 0) {
                throw books.existsById(bookId) ? conflict("Book is already on loan") : notFound("Book");
            }
            // Throwing here rolls back the claim on the book.
            if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(request.borrower()) >= MAX_OPEN_LOANS) {
                throw conflict("Borrower already has " + MAX_OPEN_LOANS + " books on loan");
            }
            Loan loan = loans.save(new Loan(books.getReferenceById(bookId), request.borrower()));
            return loanMapper.toResponse(loan);
        });
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findById(loanId).orElseThrow(() -> notFound("Loan"));
        Long bookId = loan.getBook().getId();
        if (loans.markReturned(loanId) == 0) {
            throw conflict("Loan is already returned");
        }
        books.markAvailable(bookId);
        // The bulk updates cleared the persistence context, so this reads the loan as it now is.
        return loans.findById(loanId).map(loanMapper::toResponse).orElseThrow();
    }

    private static ResponseStatusException notFound(String what) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
