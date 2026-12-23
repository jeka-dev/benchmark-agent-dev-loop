package com.example.library;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;
    private final BookCsv bookCsv;
    private final TransactionTemplate transaction;
    private final Object borrowingLock = new Object();

    LibraryService(BookRepository books, LoanRepository loans, BookMapper bookMapper, LoanMapper loanMapper,
                   BookCsv bookCsv, TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.bookCsv = bookCsv;
        this.transaction = transaction;
    }

    @Transactional
    BookResponse addBook(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    @Transactional(readOnly = true)
    List<BookResponse> listBooks() {
        return bookMapper.toResponses(books.findAll(Sort.by("id")));
    }

    @Transactional(readOnly = true)
    BookResponse getBook(long id) {
        return bookMapper.toResponse(findBook(id));
    }

    @Transactional(readOnly = true)
    String exportBooks() {
        return bookCsv.write(listBooks());
    }

    /** Imports all the books of the specified CSV, or none if any of them is invalid. */
    @Transactional
    ImportResponse importBooks(String csv) {
        List<Book> imported = bookCsv.read(csv).stream()
                .map(book -> new Book(book.title(), book.author()))
                .toList();
        books.saveAll(imported);
        return new ImportResponse(imported.size());
    }

    /**
     * Borrowings run one at a time, each one committed before the next one starts. Otherwise, concurrent requests of
     * a borrower could each miss the loans of the others, and exceed the limit together. A lock in this process is
     * enough, as the in-memory database is never shared with another one.
     */
    LoanResponse borrowBook(long bookId, LoanRequest request) {
        synchronized (borrowingLock) {
            return transaction.execute(status -> {
                Book book = findBook(bookId);
                checkCanBorrow(request.borrower());
                return loanMapper.toResponse(loans.save(book.lendTo(request.borrower())));
            });
        }
    }

    @Transactional
    LoanResponse returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.close();
        return loanMapper.toResponse(loan);
    }

    private void checkCanBorrow(String borrower) {
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
    }

    private Book findBook(long id) {
        return books.findById(id)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

}
