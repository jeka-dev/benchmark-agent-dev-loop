package library;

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

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    public int addBooks(List<Book> newBooks) {
        return books.saveAll(newBooks).size();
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
     * Synchronized so that concurrent requests can't exceed the loan limit. The transaction is managed inside the
     * method, to be committed before the next thread counts the loans. The lock is enough for a single instance,
     * which is all there can be with an in-memory database.
     */
    @Transactional(propagation = Propagation.NEVER)
    public synchronized Loan borrow(Long bookId, String borrower) {
        return transaction.execute(status -> lend(bookId, borrower));
    }

    private Loan lend(Long bookId, String borrower) {
        if (books.markBorrowed(bookId) == 0) {
            if (!books.existsById(bookId)) {
                throw notFound("Book", bookId);
            }
            throw conflict("Book " + bookId + " is already on loan");
        }
        // Throwing rolls the transaction back, which leaves the book available
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw conflict(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loans.save(new Loan(books.getReferenceById(bookId), borrower));
    }

    public Loan returnLoan(Long loanId) {
        int updated = loans.markReturned(loanId);
        Loan loan = loans.findById(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (updated == 0) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        books.markAvailable(loan.getBook().getId());
        return loan;
    }

    private static ResponseStatusException notFound(String what, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
