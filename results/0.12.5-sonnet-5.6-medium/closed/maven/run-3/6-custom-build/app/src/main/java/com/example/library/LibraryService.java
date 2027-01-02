package com.example.library;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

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

    @Transactional
    public BookResponse addBook(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** Saves all the books in one transaction and returns how many were created. */
    @Transactional
    public int addBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream()
                .map(request -> new Book(request.title(), request.author()))
                .toList()).size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(bookMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(bookMapper::toResponse).orElseThrow(() -> notFound("Book", id));
    }

    /**
     * Borrows are serialised, as concurrent ones could otherwise both take the same book or take a
     * borrower past the limit. The lock is held until the transaction has committed. It only covers
     * this process, which is enough as long as the database is in memory.
     */
    public synchronized LoanResponse borrow(Long bookId, LoanRequest request) {
        return transaction.execute(status -> {
            Book book = books.findById(bookId).orElseThrow(() -> notFound("Book", bookId));
            if (!book.isAvailable()) {
                throw conflict("Book " + bookId + " is already on loan");
            }
            String borrowerKey = Loan.borrowerKey(request.borrower());
            if (loans.countByBorrowerKeyAndReturnedFalse(borrowerKey) >= MAX_LOANS_PER_BORROWER) {
                throw conflict("Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
            }
            book.lend();
            return loanMapper.toResponse(loans.save(new Loan(book, request.borrower())));
        });
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " has already been returned");
        }
        loan.markReturned();
        loan.getBook().giveBack();
        return loanMapper.toResponse(loan);
    }

    private static ResponseStatusException notFound(String what, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
