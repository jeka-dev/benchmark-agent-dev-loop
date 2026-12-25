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

    public BookResponse addBook(BookRequest request) {
        return BookResponse.from(books.save(new Book(request.title(), request.author())));
    }

    /** Saves all the books in one transaction. */
    public int addBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList()).size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(BookResponse::from).orElseThrow(() -> notFound("Book"));
    }

    public LoanResponse borrow(Long bookId, LoanRequest request) {
        if (books.markBorrowed(bookId) == 0) {
            throw books.existsById(bookId) ? conflict("Book is already on loan") : notFound("Book");
        }
        Loan loan = loans.save(new Loan(books.getReferenceById(bookId), request.borrower()));
        return new LoanResponse(loan.getId(), bookId, loan.getBorrower(), false);
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findById(loanId).orElseThrow(() -> notFound("Loan"));
        if (loans.markReturned(loanId) == 0) {
            throw conflict("Loan is already returned");
        }
        Long bookId = loan.getBook().getId();
        books.markAvailable(bookId);
        return new LoanResponse(loanId, bookId, loan.getBorrower(), true);
    }

    private static ResponseStatusException notFound(String what) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
