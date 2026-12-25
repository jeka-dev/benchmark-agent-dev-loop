package com.example.library;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Transactional
public class LibraryService {

    static final int MAX_ACTIVE_LOANS = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final Lock borrowLock = new ReentrantLock();

    public LibraryService(BookRepository books, LoanRepository loans,
            PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public BookResponse createBook(BookRequest request) {
        return BookResponse.from(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books, or none if any of them fails. */
    public int createBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList()).size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(BookResponse::from).orElseThrow(() -> bookNotFound(id));
    }

    /**
     * Borrows are serialized, so that simultaneous requests cannot exceed the limit per borrower. The lock
     * has to be held until the commit, hence the explicit transaction. An in-process lock is sufficient
     * because the in-memory database is private to this process.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LoanResponse borrowBook(Long bookId, LoanRequest request) {
        borrowLock.lock();
        try {
            return transaction.execute(status -> createLoan(bookId, request.borrower()));
        } finally {
            borrowLock.unlock();
        }
    }

    private LoanResponse createLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> bookNotFound(bookId));
        // Checks that the book is available; saved only once the limit has been checked too.
        Loan loan = new Loan(book, borrower);
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_ACTIVE_LOANS) {
            throw new ConflictException(borrower + " already has " + MAX_ACTIVE_LOANS + " books on loan");
        }
        return LoanResponse.from(loans.save(loan));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.markReturned();
        return LoanResponse.from(loan);
    }

    private static NotFoundException bookNotFound(Long id) {
        return new NotFoundException("Book " + id + " not found");
    }
}
