package com.example.library;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Transactional
class LibraryService {

    static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final BookMapper bookMapper;

    private final LoanMapper loanMapper;

    private final TransactionTemplate transaction;

    private final Object borrowLock = new Object();

    LibraryService(BookRepository books, LoanRepository loans, BookMapper bookMapper, LoanMapper loanMapper,
            TransactionTemplate transaction) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    BookResponse addBook(String title, String author) {
        return bookMapper.toResponse(books.save(new Book(title, author)));
    }

    /** Adds all the books, or none if one fails. Returns their number. */
    int addBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList()).size();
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
     * Borrowings run one at a time, commit included: otherwise, concurrent ones could each count the loans of a borrower
     * before the others are saved, and exceed the limit. A lock in this JVM is enough, as the database is in its memory.
     * No transaction must surround this method, as it would commit after the lock is released.
     */
    @Transactional(propagation = Propagation.NEVER)
    LoanResponse borrowBook(long bookId, String borrower) {
        synchronized (borrowLock) {
            return transaction.execute(status -> loanMapper.toResponse(lend(bookId, borrower)));
        }
    }

    LoanResponse returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.close();
        return loanMapper.toResponse(loan);
    }

    private Loan lend(long bookId, String borrower) {
        Loan loan = findBook(bookId).lendTo(borrower);
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loans.save(loan);
    }

    private Book findBook(long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

}
