package com.example.library;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(Long id) {
        return books.findById(id).map(BookResponse::from).orElseThrow(() -> bookNotFound(id));
    }

    public LoanResponse borrowBook(Long bookId, String borrower) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> bookNotFound(bookId));
        return LoanResponse.from(loans.save(new Loan(book, borrower)));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan %d not found".formatted(loanId)));
        loan.close();
        return LoanResponse.from(loan);
    }

    private static NotFoundException bookNotFound(Long id) {
        return new NotFoundException("Book %d not found".formatted(id));
    }
}
