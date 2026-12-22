package com.example.library;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
class LibraryService {

    private final BookRepository books;

    private final LoanRepository loans;

    LibraryService(BookRepository books, LoanRepository loans) {
        this.books = books;
        this.loans = loans;
    }

    BookResponse createBook(BookRequest request) {
        return BookResponse.of(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books, or none if one fails. Returns the number of created books. */
    int createBooks(List<BookRequest> requests) {
        return books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList()).size();
    }

    @Transactional(readOnly = true)
    List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::of).toList();
    }

    @Transactional(readOnly = true)
    BookResponse getBook(long id) {
        return BookResponse.of(findBook(id));
    }

    LoanResponse borrowBook(long bookId, LoanRequest request) {
        return LoanResponse.of(loans.save(new Loan(findBook(bookId), request.borrower())));
    }

    LoanResponse returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return LoanResponse.of(loan);
    }

    private Book findBook(long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

}
