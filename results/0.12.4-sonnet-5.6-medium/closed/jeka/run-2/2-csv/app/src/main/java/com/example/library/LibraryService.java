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

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** All the books are created, or none of them. */
    public int addBooks(List<BookCsv.Row> rows) {
        books.saveAll(rows.stream().map(row -> new Book(row.title(), row.author())).toList());
        return rows.size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> notFound("book", id));
    }

    public Loan borrow(long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> notFound("book", bookId));
        if (!book.isAvailable()) {
            throw conflict("Book " + bookId + " is already on loan");
        }
        book.markBorrowed();
        return loans.save(new Loan(book, borrower));
    }

    public Loan returnLoan(long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> notFound("loan", loanId));
        if (loan.isReturned()) {
            throw conflict("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().markReturned();
        return loan;
    }

    private static ResponseStatusException notFound(String what, long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown " + what + " " + id);
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
