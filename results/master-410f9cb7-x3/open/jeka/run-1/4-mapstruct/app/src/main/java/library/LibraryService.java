package library;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Service
@Transactional
class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final TransactionTemplate transaction;

    /**
     * Without it, simultaneous loans of different books to the same borrower could exceed the limit, as none sees
     * the others. A lock in the JVM is enough because the database lives in it too.
     */
    private final Lock borrowLock = new ReentrantLock();

    LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
    }

    Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Adds all the books, or none if one of them can't be added. */
    List<Book> addBooks(List<Book> newBooks) {
        return books.saveAll(newBooks);
    }

    @Transactional(readOnly = true)
    List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("No book with id " + id));
    }

    /** Runs its own transaction, as it must be committed before the lock is released. */
    @Transactional(propagation = Propagation.NEVER)
    Loan borrowBook(long bookId, String borrower) {
        borrowLock.lock();
        try {
            return transaction.execute(status -> {
                Book book = getBook(bookId);
                if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
                    throw new ConflictException(
                            borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
                }
                return loans.save(new Loan(book, borrower));
            });
        } finally {
            borrowLock.unlock();
        }
    }

    Loan returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("No loan with id " + loanId));
        loan.giveBack();
        return loan;
    }

}
