package library;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

@Service
@Transactional
public class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final TransactionTemplate transaction;

    // A JVM lock is enough: the in-memory database belongs to this process
    private final Object borrowLock = new Object();

    public LibraryService(BookRepository books, LoanRepository loans, PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Adds all the books, or none if one of them fails. */
    public void addBooks(List<Book> newBooks) {
        books.saveAll(newBooks);
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> bookNotFound(id));
    }

    /**
     * Lends a book. The transaction must start and commit while holding the lock: otherwise concurrent requests of a
     * borrower would not see each other's loans, and could exceed the limit.
     */
    @Transactional(propagation = Propagation.NEVER)
    public Loan borrowBook(long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> lend(bookId, borrower));
        }
    }

    private Loan lend(long bookId, String borrower) {
        Book book = books.findForUpdateById(bookId).orElseThrow(() -> bookNotFound(bookId));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loans.save(new Loan(book, borrower));
    }

    public Loan returnLoan(long loanId) {
        Loan loan = loans.findForUpdateById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.close();
        return loan;
    }

    private static NotFoundException bookNotFound(long id) {
        return new NotFoundException("Book " + id + " not found");
    }

}
