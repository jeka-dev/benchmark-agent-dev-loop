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

    private static final int MAX_OPEN_LOANS = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    public int addBooks(List<BookController.NewBook> newBooks) {
        return books.saveAll(newBooks.stream().map(b -> new Book(b.title(), b.author())).toList()).size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(Long id) {
        return books.findById(id).orElseThrow(() -> notFound("Book", id));
    }

    /**
     * Loans are created one at a time, otherwise simultaneous requests could all pass the limit check.
     * The lock is held until the transaction has committed. It only covers this application instance.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public synchronized Loan borrow(Long bookId, String borrower) {
        return transaction.execute(status -> createLoan(bookId, borrower));
    }

    private Loan createLoan(Long bookId, String borrower) {
        if (books.markBorrowed(bookId) == 0) {
            if (!books.existsById(bookId)) {
                throw notFound("Book", bookId);
            }
            throw conflict("Book " + bookId + " is already on loan");
        }
        // Throwing rolls the transaction back, which leaves the book available.
if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_OPEN_LOANS) {
    throw conflict(borrower + " already has " + MAX_OPEN_LOANS + " books on loan");
}
return loans.save(new Loan(books.getReferenceById(bookId), borrower));
    }

    public Loan returnLoan(Long loanId) {
        if (loans.markReturned(loanId) == 0) {
            if (!loans.existsById(loanId)) {
                throw notFound("Loan", loanId);
            }
            throw conflict("Loan " + loanId + " is already returned");
        }
        Loan loan = loans.findById(loanId).orElseThrow();
        books.markAvailable(loan.getBook().getId());
        return loan;
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
