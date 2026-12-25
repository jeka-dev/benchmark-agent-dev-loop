package com.example.library;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final TransactionTemplate transaction;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;
    private final Object lendingLock = new Object();

    public LibraryService(BookRepository books, LoanRepository loans, TransactionTemplate transaction,
            BookMapper bookMapper, LoanMapper loanMapper) {
        this.books = books;
        this.loans = loans;
        this.transaction = transaction;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    public BookDto addBook(NewBook newBook) {
        return bookMapper.toDto(books.save(toEntity(newBook)));
    }

    /** Saves all the books in one transaction: all or none. */
    public int addBooks(List<NewBook> newBooks) {
        return books.saveAll(newBooks.stream().map(LibraryService::toEntity).toList()).size();
    }

    @Transactional(readOnly = true)
    public List<BookDto> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(bookMapper::toDto).toList();
    }

    @Transactional(readOnly = true)
    public BookDto getBook(Long id) {
        return books.findById(id).map(bookMapper::toDto).orElseThrow(() -> notFound("Book", id));
    }

    /**
     * Loans are granted one at a time, so that concurrent requests can neither lend a book twice nor exceed the
     * limit of a borrower. The lock is held until the transaction is committed. It only covers this instance,
     * which is enough with an in-memory database.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public LoanDto borrow(Long bookId, String borrower) {
        synchronized (lendingLock) {
            return transaction.execute(status -> lend(bookId, borrower));
        }
    }

    private LoanDto lend(Long bookId, String borrower) {
        Book book = books.findById(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw conflict(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.lend();
        return loanMapper.toDto(loans.save(new Loan(book, borrower)));
    }

    public LoanDto returnLoan(Long loanId) {
        Loan loan = loans.findForUpdate(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().giveBack();
        return loanMapper.toDto(loan);
    }

    private static Book toEntity(NewBook newBook) {
        return new Book(newBook.title(), newBook.author());
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
