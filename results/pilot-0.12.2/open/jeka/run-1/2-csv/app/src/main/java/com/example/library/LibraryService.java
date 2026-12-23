package com.example.library;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class LibraryService {

    private final BookRepository books;
    private final LoanRepository loans;
    private final BookCsv bookCsv;

    LibraryService(BookRepository books, LoanRepository loans, BookCsv bookCsv) {
        this.books = books;
        this.loans = loans;
        this.bookCsv = bookCsv;
    }

    BookResponse addBook(BookRequest request) {
        return BookResponse.of(books.save(new Book(request.title(), request.author())));
    }

    @Transactional(readOnly = true)
    List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::of).toList();
    }

    @Transactional(readOnly = true)
    BookResponse getBook(long id) {
        return BookResponse.of(findBook(id));
    }

    @Transactional(readOnly = true)
    String exportBooks() {
        return bookCsv.write(listBooks());
    }

    /** Imports all the books of the specified CSV, or none if any of them is invalid. */
    ImportResponse importBooks(String csv) {
        List<Book> imported = bookCsv.read(csv).stream()
                .map(book -> new Book(book.title(), book.author()))
                .toList();
        books.saveAll(imported);
        return new ImportResponse(imported.size());
    }

    LoanResponse borrowBook(long bookId, LoanRequest request) {
        Loan loan = findBook(bookId).lendTo(request.borrower());
        return LoanResponse.of(loans.save(loan));
    }

    LoanResponse returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.close();
        return LoanResponse.of(loan);
    }

    private Book findBook(long id) {
        return books.findById(id)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

}
