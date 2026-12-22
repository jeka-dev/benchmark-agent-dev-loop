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

    /** Creates all the given books, or none of them if one fails. */
    public int importBooks(List<CreateBookRequest> newBooks) {
        return books.saveAll(newBooks.stream().map(b -> new Book(b.title(), b.author())).toList()).size();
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
        return LoanResponse.from(loans.save(book.lendTo(borrower)));
    }

    public LoanResponse returnLoan(Long loanId) {
        Loan loan = loans.findByIdForUpdate(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.markReturned();
        return LoanResponse.from(loan);
    }

    private static NotFoundException bookNotFound(Long id) {
        return new NotFoundException("Book " + id + " not found");
    }
}
