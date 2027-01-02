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

    /** Saves all the books in one transaction and returns how many there were. */
    public int addBooks(List<Book> newBooks) {
        return books.saveAll(newBooks).size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(Long id) {
        return books.findById(id).orElseThrow(() -> notFound("Book"));
    }

    public Loan borrow(Long bookId, String borrower) {
        if (books.markBorrowed(bookId) == 0) {
            throw books.existsById(bookId) ? conflict("Book is already on loan") : notFound("Book");
        }
        return loans.save(new Loan(getBook(bookId), borrower));
    }

    public Loan returnLoan(Long loanId) {
        if (loans.markReturned(loanId) == 0) {
            throw loans.existsById(loanId) ? conflict("Loan is already returned") : notFound("Loan");
        }
        Loan loan = loans.findById(loanId).orElseThrow(() -> notFound("Loan"));
        Long bookId = loan.getBook().getId();
        books.markAvailable(bookId);
        return loan;
    }

    private static ResponseStatusException notFound(String what) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " not found");
    }

    private static ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }
}
