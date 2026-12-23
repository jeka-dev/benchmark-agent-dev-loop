package library;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.util.List;

@Service
@Transactional
class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final BookMapper bookMapper;

    private final LoanMapper loanMapper;

    private final TransactionOperations transaction;

    private final Object borrowLock = new Object();

    LibraryService(BookRepository books, LoanRepository loans, BookMapper bookMapper, LoanMapper loanMapper,
            TransactionOperations transaction) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    BookResponse createBook(String title, String author) {
        return bookMapper.toResponse(books.save(new Book(title, author)));
    }

    /** Creates all the books, or none if one fails. */
    void createBooks(List<BookRequest> requests) {
        books.saveAll(requests.stream().map(request -> new Book(request.title(), request.author())).toList());
    }

    @Transactional(readOnly = true)
    List<BookResponse> listBooks() {
        return bookMapper.toResponses(books.findAll(Sort.by("id")));
    }

    @Transactional(readOnly = true)
    BookResponse getBook(long id) {
        return bookMapper.toResponse(findBook(id));
    }

    /**
     * Books are borrowed one at a time, each loan being committed before the next one starts. Otherwise, concurrent
     * loans of a borrower would not see each other, and could exceed the limit. A lock in this process is enough, as
     * the in-memory database is not shared with other processes.
     */
    @Transactional(propagation = Propagation.NEVER)
    LoanResponse borrowBook(long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> {
                Book book = findBook(bookId);
                if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
                    throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER
                            + " books on loan");
                }
                return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
            });
        }
    }

    LoanResponse returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.markReturned();
        return loanMapper.toResponse(loan);
    }

    private Book findBook(long id) {
        return books.findById(id)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

}
