package com.example.library;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Transactional
public class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;
    private final TransactionTemplate transaction;
    private final Object borrowingLock = new Object();

    public LibraryService(BookRepository books, LoanRepository loans, BookMapper bookMapper, LoanMapper loanMapper,
            PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public BookResponse createBook(String title, String author) {
        return bookMapper.toResponse(books.save(new Book(title, author)));
    }

    /** Creates all the books, or none if one fails. */
    public int importBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList()).size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return bookMapper.toResponses(books.findAll(Sort.by("id")));
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(long id) {
        return bookMapper.toResponse(findBook(id));
    }

    /**
     * Borrowings run one at a time, each committed before the next one counts the loans: otherwise concurrent requests
     * could exceed the limit. A lock in the JVM is enough, as the in-memory database belongs to this process.
     */
    @Transactional(propagation = Propagation.NEVER)
    public LoanResponse borrowBook(long bookId, String borrower) {
        synchronized (borrowingLock) {
            return transaction.execute(status -> {
                Book book = findBook(bookId);
                if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
                    throw new ConflictException(
                            borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
                }
                return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
            });
        }
    }

    public LoanResponse returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.markReturned();
        return loanMapper.toResponse(loan);
    }

    private Book findBook(long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }
}
