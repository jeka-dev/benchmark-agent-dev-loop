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

    private final BookRepository books;
    private final LoanRepository loans;

    public LibraryService(BookRepository books, LoanRepository loans) {
        this.books = books;
        this.loans = loans;
    }

    public BookResponse addBook(String title, String author) {
        return BookResponse.from(books.save(new Book(title, author)));
    }

    /** Adds all the books in one transaction: either all are stored or none. */
    public int addBooks(List<CreateBookRequest> requests) {
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return requests.size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(BookResponse::from).orElseThrow(() -> notFound("Book", id));
    }

    public LoanResponse borrow(Long bookId, String borrower) {
        if (!books.existsById(bookId)) {
            throw notFound("Book", bookId);
        }
        if (books.markBorrowed(bookId) == 0) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        Loan loan = loans.save(new Loan(books.getReferenceById(bookId), borrower));
        return new LoanResponse(loan.getId(), bookId, borrower, false);
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findById(loanId).orElseThrow(() -> notFound("Loan", loanId));
        Long bookId = loan.getBook().getId();
        String borrower = loan.getBorrower();
        if (loans.markReturned(loanId) == 0) {
            throw conflict("Loan " + loanId + " has already been returned");
        }
        books.markAvailable(bookId);
        return new LoanResponse(loanId, bookId, borrower, true);
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
