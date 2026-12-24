package com.example.library;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class LibraryService {

    private static final int MAX_LOANS_PER_BORROWER = 3;

    private final BookRepository books;
    private final LoanRepository loans;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    public LibraryService(
            BookRepository books, LoanRepository loans, BookMapper bookMapper, LoanMapper loanMapper) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    public BookResponse createBook(CreateBookRequest request) {
        Book book = books.save(new Book(request.title(), request.author()));
        return bookMapper.toResponse(book);
    }

    /** Creates all the books in one transaction and returns how many there were. */
    public int importBooks(List<CreateBookRequest> requests) {
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return requests.size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(bookMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(bookMapper::toResponse).orElseThrow(() -> notFound("Book", id));
    }

    public LoanResponse borrowBook(Long bookId, BorrowRequest request) {
        Book book = books.findById(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        if (loans.countByBorrowerKeyAndReturnedFalse(Loan.borrowerKey(request.borrower())) >= MAX_LOANS_PER_BORROWER) {
            throw conflict("Borrower already has " + MAX_LOANS_PER_BORROWER + " books on loan");
        }
        book.markBorrowed();
        return loanMapper.toResponse(loans.save(new Loan(book, request.borrower())));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " has already been returned");
        }
        loan.markReturned();
        loan.getBook().markReturned();
        return loanMapper.toResponse(loan);
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
