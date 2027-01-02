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

    public BookResponse createBook(String title, String author) {
        return BookResponse.from(books.save(new Book(title, author)));
    }

    /** Saves all the books in one transaction, and returns how many. */
    public int importBooks(List<BookCsv.Row> rows) {
        return books.saveAll(rows.stream().map(row -> new Book(row.title(), row.author())).toList()).size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return BookResponse.from(findBook(id));
    }

    public LoanResponse borrow(Long bookId, String borrower) {
        if (books.markBorrowed(bookId) == 0) {
            findBook(bookId); // 404 if the book does not exist
            throw new ResponseStatusException(CONFLICT, "Book is already on loan");
        }
        return LoanResponse.from(loans.save(new Loan(findBook(bookId), borrower)));
    }

    public LoanResponse returnLoan(Long loanId) {
        if (loans.markReturned(loanId) == 0) {
            findLoan(loanId); // 404 if the loan does not exist
            throw new ResponseStatusException(CONFLICT, "Loan is already returned");
        }
        Loan loan = findLoan(loanId);
        LoanResponse response = LoanResponse.from(loan);
        books.markAvailable(response.bookId());
        return response;
    }

    private Book findBook(Long id) {
        return books.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Book not found"));
    }

    private Loan findLoan(Long id) {
        return loans.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Loan not found"));
    }
}
