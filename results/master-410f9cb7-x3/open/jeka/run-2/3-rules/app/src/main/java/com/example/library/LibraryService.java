package com.example.library;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import com.example.library.BookController.BookRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Transactional
class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final TransactionTemplate transaction;

    /** The database is private to this process, so a lock in memory is enough. */
    private final Lock borrowing = new ReentrantLock();

    LibraryService(BookRepository books, LoanRepository loans, PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Adds all the books or, on error, none. */
    int addBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream()
                .map(request -> new Book(request.title(), request.author()))
                .toList()).size();
    }

    @Transactional(readOnly = true)
    List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    Book getBook(long id) {
        return books.findById(id)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    /**
     * Borrowings run one at a time, commit included: otherwise, concurrent ones could each count the loans of the
     * borrower before the others are visible, and exceed the limit together.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    Loan borrowBook(long bookId, String borrower) {
        borrowing.lock();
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
            borrowing.unlock();
        }
    }

    Loan returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.markReturned();
        return loan;
    }

}
