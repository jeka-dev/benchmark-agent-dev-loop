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

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;
    private final Object borrowLock = new Object();

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction,
                          BookMapper bookMapper, LoanMapper loanMapper) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    @Transactional
    public BookResponse addBook(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** All or nothing: the surrounding transaction covers every insert. */
    @Transactional
    public int addBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList()).size();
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
     * Borrows are made one at a time, and the lock is held until the transaction has committed. Otherwise
     * concurrent requests could lend one book twice, or take a borrower over the limit. The lock is local
     * to this process, which is enough because the in-memory database is too.
     */
    public LoanResponse borrow(Long bookId, LoanRequest request) {
        synchronized (borrowLock) {
            return transaction.execute(status -> lend(bookId, request.borrower()));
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
        book.markBorrowed();
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().markReturned();
        return loanMapper.toResponse(loan);
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
