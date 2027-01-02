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

    public BookResponse createBook(BookRequest request) {
        return BookResponse.from(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books, or none of them if one fails. */
    public int createBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList()).size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(BookResponse::from).orElseThrow(() -> bookNotFound(id));
    }

    public LoanResponse borrowBook(Long bookId, LoanRequest request) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> bookNotFound(bookId));
        if (!book.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Book " + bookId + " is already on loan");
        }
        book.setAvailable(false);
        return LoanResponse.from(loans.save(new Loan(book, request.borrower())));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Loan " + loanId + " is already returned");
        }
        loan.setReturned(true);
        loan.getBook().setAvailable(true);
        return LoanResponse.from(loan);
    }

    private static ResponseStatusException bookNotFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Book " + id + " not found");
    }
}
