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

/** Only DTOs leave this class: entities are mapped before the end of the transaction. */
@Service
@Transactional
class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final BookMapper bookMapper;

    private final LoanMapper loanMapper;

    private final TransactionTemplate transaction;

    /** The database is private to this process, so a lock in memory is enough. */
    private final Lock borrowing = new ReentrantLock();

    LibraryService(BookRepository books, LoanRepository loans, BookMapper bookMapper, LoanMapper loanMapper,
            PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    BookDto addBook(String title, String author) {
        return bookMapper.toDto(books.save(new Book(title, author)));
    }

    /** Adds all the books or, on error, none. */
    int addBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream()
                .map(request -> new Book(request.title(), request.author()))
                .toList()).size();
    }

    @Transactional(readOnly = true)
    List<BookDto> listBooks() {
        return bookMapper.toDtos(books.findAll(Sort.by("id")));
    }

    @Transactional(readOnly = true)
    BookDto getBook(long id) {
        return bookMapper.toDto(findBook(id));
    }

    /**
     * Borrowings run one at a time, commit included: otherwise, concurrent ones could each count the loans of the
     * borrower before the others are visible, and exceed the limit together.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    LoanDto borrowBook(long bookId, String borrower) {
        borrowing.lock();
        try {
            return transaction.execute(status -> {
                Book book = findBook(bookId);
                if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
                    throw new ConflictException(
                            borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
                }
                return loanMapper.toDto(loans.save(new Loan(book, borrower)));
            });
        } finally {
            borrowing.unlock();
        }
    }

    LoanDto returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.markReturned();
        return loanMapper.toDto(loan);
    }

    private Book findBook(long id) {
        return books.findById(id)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

}
