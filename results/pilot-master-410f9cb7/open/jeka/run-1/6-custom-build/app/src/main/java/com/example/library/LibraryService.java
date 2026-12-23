package com.example.library;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Manages books and loans. The entities stay inside this service, which returns DTOs. */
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

    public BookDto addBook(BookRequest book) {
        return bookMapper.toDto(books.save(newBook(book)));
    }

    /** Adds all the books, or none if one fails. */
    public List<BookDto> addBooks(List<BookRequest> newBooks) {
        return bookMapper.toDtos(books.saveAll(newBooks.stream().map(LibraryService::newBook).toList()));
    }

    @Transactional(readOnly = true)
    public List<BookDto> listBooks() {
        return bookMapper.toDtos(books.findAll(Sort.by("id")));
    }

    @Transactional(readOnly = true)
    public BookDto getBook(long id) {
        return bookMapper.toDto(findBook(id));
    }

    /**
     * Lends a book, unless the borrower already has the maximum number of books.
     * <p>
     * Loans are created one at a time, each committed before the next starts: otherwise concurrent requests of a
     * borrower could all pass the check, and exceed the limit. A lock in this process is enough, as nothing else
     * accesses its in-memory database.
     */
    @Transactional(propagation = Propagation.NEVER) // the transaction must start and end while holding the lock
    public LoanDto borrowBook(long bookId, String borrower) {
        synchronized (borrowingLock) {
            return transaction.execute(status -> {
                Book book = findBook(bookId);
                if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
                    throw new ConflictException(
                            borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
                }
                return loanMapper.toDto(loans.save(book.lendTo(borrower)));
            });
        }
    }

    public LoanDto returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return loanMapper.toDto(loan);
    }

    private Book findBook(long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    private static Book newBook(BookRequest request) {
        return new Book(request.title(), request.author());
    }

}
