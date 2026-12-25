package com.example.library;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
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
    private final Lock borrowLock = new ReentrantLock();

    public LibraryService(BookRepository books, LoanRepository loans, BookMapper bookMapper,
            LoanMapper loanMapper, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    public BookResponse createBook(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books in a single transaction: either all of them are saved or none. */
    public int createBooks(List<BookRequest> requests) {
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return requests.size();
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
     * Borrows are serialized, commit included: otherwise concurrent requests for different books could each
     * see room for one more loan and together exceed the limit. A JVM lock is enough because the in-memory
     * database belongs to this process only.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LoanResponse borrowBook(long bookId, LoanRequest request) {
        borrowLock.lock();
        try {
            return transaction.execute(status -> doBorrow(bookId, request.borrower()));
        } finally {
            borrowLock.unlock();
        }
    }

    private LoanResponse doBorrow(long bookId, String borrower) {
        Book book = findBook(bookId);
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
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
