package com.example.library;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Service
@Transactional
class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;

    private final LoanRepository loans;

    private final BookMapper bookMapper;

    private final LoanMapper loanMapper;

    private final TransactionOperations transaction;

    private final Lock borrowing = new ReentrantLock();

    LibraryService(BookRepository books, LoanRepository loans, BookMapper bookMapper, LoanMapper loanMapper,
            TransactionOperations transaction) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
        this.transaction = transaction;
    }

    BookResponse createBook(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books, or none if one fails. Returns the number of created books. */
    int createBooks(List<BookRequest> requests) {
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
     * Borrowings run one at a time, otherwise concurrent ones could each see room for one more loan and exceed the
     * limit together. The transaction is inside the lock, for the next borrowing to see the committed loan.
     * A JVM lock is enough as the in-memory database is not shared with other processes.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    LoanResponse borrowBook(long bookId, LoanRequest request) {
        borrowing.lock();
        try {
            return transaction.execute(status -> createLoan(bookId, request.borrower()));
        } finally {
            borrowing.unlock();
        }
    }

    LoanResponse returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return loanMapper.toResponse(loan);
    }

    private LoanResponse createLoan(long bookId, String borrower) {
        Book book = findBook(bookId);
        if (loans.countByBorrowerIgnoreCaseAndReturnedFalse(borrower) >= MAX_LOANS_PER_BORROWER) {
            throw new ConflictException(
                    borrower + " already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        return loanMapper.toResponse(loans.save(new Loan(book, borrower)));
    }

    private Book findBook(long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

}
