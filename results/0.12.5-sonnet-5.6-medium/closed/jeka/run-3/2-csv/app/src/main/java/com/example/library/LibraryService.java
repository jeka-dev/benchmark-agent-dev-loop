package com.example.library;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import java.util.List;

import org.springframework.data.domain.Sort;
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

    public int addBooks(List<BookCsv.Row> rows) {
        rows.forEach(row -> addBook(row.title(), row.author()));
        return rows.size();
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(Long id) {
        return books.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Unknown book: " + id));
    }

    public Loan borrow(Long bookId, String borrower) {
        if (books.markBorrowed(bookId) == 0) {
            getBook(bookId); // 404 if the book does not exist
            throw new ResponseStatusException(CONFLICT, "Book already on loan: " + bookId);
        }
        return loans.save(new Loan(getBook(bookId), borrower));
    }

    public Loan returnLoan(Long loanId) {
        boolean closed = loans.markReturned(loanId) == 1;
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Unknown loan: " + loanId));
        if (!closed) {
            throw new ResponseStatusException(CONFLICT, "Loan already returned: " + loanId);
        }
        Long bookId = loan.getBook().getId();
        books.markAvailable(bookId);
        return loan;
    }
}
