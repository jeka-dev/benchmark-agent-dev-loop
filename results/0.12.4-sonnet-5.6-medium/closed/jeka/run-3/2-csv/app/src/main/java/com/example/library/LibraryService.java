package com.example.library;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class LibraryService {

    private final BookRepository books;

    private final LoanRepository loans;

    public LibraryService(BookRepository books, LoanRepository loans) {
        this.books = books;
        this.loans = loans;
    }

    /** Creates all the books in a single transaction and returns their number. */
    public int importBooks(List<BookCsv.Row> rows) {
        return books.saveAll(rows.stream().map(row -> new Book(row.title(), row.author())).toList()).size();
    }

    public BookResponse addBook(String title, String author) {
        return BookResponse.of(books.save(new Book(title, author)));
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(BookResponse::of).orElseThrow(() -> notFound("Book", id));
    }

    public LoanResponse borrow(Long bookId, String borrower) {
        Book book = books.findForUpdate(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        book.setAvailable(false);
        return LoanResponse.of(loans.save(new Loan(book, borrower)));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findForUpdate(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().setAvailable(true);
        return LoanResponse.of(loan);
    }

    private static ResponseStatusException notFound(String type, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
