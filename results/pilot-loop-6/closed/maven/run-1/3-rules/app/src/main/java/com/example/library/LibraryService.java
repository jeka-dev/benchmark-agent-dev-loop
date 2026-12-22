package com.example.library;

import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Transactional
public class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final ReentrantLock borrowing = new ReentrantLock();

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    public BookResponse createBook(String title, String author) {
        return BookResponse.from(books.save(new Book(title, author)));
    }

    /** Creates all the given books, or none of them if one fails. */
    public int importBooks(List<CreateBookRequest> newBooks) {
        return books.saveAll(newBooks.stream().map(b -> new Book(b.title(), b.author())).toList()).size();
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
     * Loans are created one at a time: otherwise, concurrent requests for different books could each see
     * room for one more loan and exceed the limit. The lock must be held until the transaction commits,
     * hence the explicit transaction. It is enough as the in-memory database has a single application.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LoanResponse borrowBook(Long bookId, String borrower) {
        borrowing.lock();
        try {
            return transaction.execute(status -> createLoan(bookId, borrower));
        } finally {
            borrowing.unlock();
        }
    }

    private LoanResponse createLoan(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> bookNotFound(bookId));
        if (loans.countCurrentLoans(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return LoanResponse.from(loans.save(book.lendTo(borrower)));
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
