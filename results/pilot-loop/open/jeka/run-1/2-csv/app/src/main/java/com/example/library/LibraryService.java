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

    public Book createBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Saves all the books in a single transaction: either all of them are created, or none. */
    public int importBooks(List<Book> newBooks) {
        return books.saveAll(newBooks).size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> bookNotFound(id));
    }

    public Loan borrowBook(long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> bookNotFound(bookId));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        book.setAvailable(false);
        return loans.save(new Loan(book, borrower));
    }

    public Loan returnLoan(long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.markReturned();
        loan.getBook().setAvailable(true);
        return loan;
    }

    private static NotFoundException bookNotFound(long id) {
        return new NotFoundException("Book " + id + " not found");
    }

}
