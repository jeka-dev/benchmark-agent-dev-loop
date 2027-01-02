package com.example.library;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class LibraryService {

    private static final int MAX_OPEN_LOANS = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction,
            BookMapper bookMapper, LoanMapper loanMapper) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    public BookResponse createBook(String title, String author) {
        return bookMapper.toResponse(books.save(new Book(title, author)));
    }

    /** Saves all the books in one transaction, and returns how many. */
    public int importBooks(List<BookCsv.Row> rows) {
        return books.saveAll(rows.stream().map(row -> new Book(row.title(), row.author())).toList()).size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(bookMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return bookMapper.toResponse(findBook(id));
    }

    /**
     * Borrowing is serialized, so that concurrent requests cannot all pass the loan limit check. The lock is held
     * until the transaction has committed. This is enough for a single application instance.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public synchronized LoanResponse borrow(Long bookId, String borrower) {
        return transaction.execute(status -> createLoan(bookId, borrower));
    }

    private LoanResponse createLoan(Long bookId, String borrower) {
        if (books.markBorrowed(bookId) == 0) {
            findBook(bookId); // 404 if the book does not exist
            throw new ResponseStatusException(CONFLICT, "Book is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_OPEN_LOANS) {
            // Rolling back the transaction makes the book available again.
            throw new ResponseStatusException(CONFLICT, "Borrower has too many books on loan");
        }
        return loanMapper.toResponse(loans.save(new Loan(findBook(bookId), borrower)));
    }

    public LoanResponse returnLoan(Long loanId) {
        if (loans.markReturned(loanId) == 0) {
            findLoan(loanId); // 404 if the loan does not exist
            throw new ResponseStatusException(CONFLICT, "Loan is already returned");
        }
        Loan loan = findLoan(loanId);
        LoanResponse response = loanMapper.toResponse(loan);
        books.markAvailable(response.bookId());
        return response;
    }

    private Book findBook(Long id) {
        return books.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Book not found"));
    }

    private Loan findLoan(Long id) {
        return loans.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Loan not found"));
    }
}
