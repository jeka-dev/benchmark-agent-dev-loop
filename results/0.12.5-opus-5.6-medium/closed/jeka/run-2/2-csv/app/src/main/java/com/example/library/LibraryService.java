package com.example.library;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    public Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Adds all the books, or none of them if it fails. */
    public void addBooks(List<Book> newBooks) {
        books.saveAll(newBooks);
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Unknown book " + id));
    }

    public Loan borrowBook(long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new NotFoundException("Unknown book " + bookId));
        return loans.save(new Loan(book, borrower));
    }

    public Loan returnLoan(long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Unknown loan " + loanId));
        loan.markReturned();
        return loan;
    }
}
