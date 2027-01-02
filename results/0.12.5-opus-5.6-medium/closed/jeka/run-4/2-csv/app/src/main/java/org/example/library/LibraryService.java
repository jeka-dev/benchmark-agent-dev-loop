package org.example.library;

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

    public Book createBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Creates all the books, or none if one cannot be saved. */
    public int importBooks(List<Book> newBooks) {
        return books.saveAll(newBooks).size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> notFound("Book", id));
    }

    public Loan borrowBook(long bookId, String borrower) {
        Book book = books.findForUpdateById(bookId).orElseThrow(() -> notFound("Book", bookId));
        if (!book.isAvailable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Book " + bookId + " is already on loan");
        }
        return loans.save(new Loan(book, borrower));
    }

    public Loan returnLoan(long loanId) {
        Loan loan = loans.findForUpdateById(loanId).orElseThrow(() -> notFound("Loan", loanId));
        if (loan.isReturned()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        return loan;
    }

    private static ResponseStatusException notFound(String type, long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, type + " " + id + " not found");
    }
}
