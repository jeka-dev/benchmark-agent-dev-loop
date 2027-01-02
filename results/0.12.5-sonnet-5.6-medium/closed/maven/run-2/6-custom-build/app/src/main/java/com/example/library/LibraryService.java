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

    public BookResponse addBook(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** Saves all the books in one transaction and returns how many were created. */
    public int addBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream()
                .map(request -> new Book(request.title(), request.author()))
                .toList()).size();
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
     * Borrows are handled one at a time, so that concurrent requests can neither lend a book twice nor take a
     * borrower over the limit. The lock must outlive the commit, hence the explicit transaction inside it.
     * This assumes a single application instance, which the in-memory database implies.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LoanResponse borrow(Long bookId, LoanRequest request) {
        synchronized (borrowLock) {
            return transaction.execute(status -> lend(bookId, request));
        }
    }

    private LoanResponse lend(Long bookId, LoanRequest request) {
        Book book = books.findById(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(request.borrower()) >= MAX_LOANS_PER_BORROWER) {
            throw conflict("A borrower can have at most " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.markBorrowed();
        return loanMapper.toResponse(loans.save(new Loan(book, request.borrower())));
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

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
