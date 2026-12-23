package library;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

@Service
@Transactional
public class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final TransactionTemplate transaction;

    private final ReentrantLock borrowLock = new ReentrantLock();

    LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Adds all the books, or none of them if one fails. */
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
     * Borrows are processed one at a time: otherwise, concurrent ones by the same borrower could each count the loans
     * before the others are saved, and exceed the limit. The lock is held until the transaction is committed, hence
     * the transaction started here and not by the annotation. A lock in memory is enough, as is the database.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Loan borrowBook(long bookId, String borrower) {
        borrowLock.lock();
        try {
            return transaction.execute(status -> doBorrowBook(bookId, borrower));
        } finally {
            borrowLock.unlock();
        }
    }

    private Loan doBorrowBook(long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> bookNotFound(bookId));
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loans.save(book.lendTo(borrower));
    }

    public Loan returnLoan(long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.close();
        return loan;
    }

    private static NotFoundException bookNotFound(long id) {
        return new NotFoundException("Book " + id + " not found");
    }

}
