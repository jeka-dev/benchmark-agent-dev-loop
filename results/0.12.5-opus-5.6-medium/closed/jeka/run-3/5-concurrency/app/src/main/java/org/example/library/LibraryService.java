package org.example.library;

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

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;
    private final TransactionTemplate transaction;
    private final Object borrowLock = new Object();

    public LibraryService(BookRepository books, LoanRepository loans, BookMapper bookMapper,
            LoanMapper loanMapper, PlatformTransactionManager transactionManager) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public BookResponse createBook(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books, or none if one fails. */
    public int createBooks(List<BookRequest> requests) {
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
     * Borrowings run one at a time, each committed before the next one starts: otherwise concurrent ones could all
     * count the loans of the borrower before any is saved, and exceed the limit. This relies on the database being
     * private to this process.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LoanResponse borrowBook(long bookId, LoanRequest request) {
        synchronized (borrowLock) {
            return transaction.execute(status -> {
                Loan loan = new Loan(findBook(bookId), request.borrower());
                if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(request.borrower()) >= MAX_LOANS_PER_BORROWER) {
                    throw new ConflictException("%s already has %d books on loan"
                            .formatted(request.borrower(), MAX_LOANS_PER_BORROWER));
                }
                return loanMapper.toResponse(loans.save(loan));
            });
        }
    }

    public LoanResponse returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return loanMapper.toResponse(loan);
    }

    private Book findBook(long id) {
        return books.findById(id)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }
}
