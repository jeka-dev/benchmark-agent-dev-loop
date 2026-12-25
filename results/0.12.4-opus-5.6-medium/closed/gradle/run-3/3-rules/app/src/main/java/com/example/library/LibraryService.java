package com.example.library;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Transactional
public class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final Lock borrowLock = new ReentrantLock();

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    public BookResponse createBook(BookRequest request) {
        return BookResponse.from(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books, or none if any of them cannot be saved. */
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
     * Borrows are serialized: the loan limit spans several rows, so locking the book alone would let concurrent
     * requests exceed it. A JVM lock suffices because the in-memory database belongs to this process. It must be
     * held until the commit, hence the explicit transaction inside it.
     */
    @Transactional(propagation = Propagation.NEVER)
    public LoanResponse borrowBook(Long bookId, LoanRequest request) {
        borrowLock.lock();
        try {
            return transaction.execute(status -> doBorrowBook(bookId, request.borrower()));
        } finally {
            borrowLock.unlock();
        }
    }

    private LoanResponse doBorrowBook(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> bookNotFound(bookId));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    "Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.setAvailable(false);
        return LoanResponse.from(loans.save(new Loan(book, borrower)));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().setAvailable(true);
        return LoanResponse.from(loan);
    }

    private static NotFoundException bookNotFound(Long id) {
        return new NotFoundException("Book " + id + " not found");
    }
}
