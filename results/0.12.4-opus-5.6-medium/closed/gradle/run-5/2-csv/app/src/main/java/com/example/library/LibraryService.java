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

    public BookResponse createBook(BookRequest request) {
        return BookResponse.from(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books in a single transaction: either all of them are saved or none. */
    public int createBooks(List<BookRequest> requests) {
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return requests.size();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BookResponse getBook(long id) {
        return BookResponse.from(findBook(id));
    }

    public LoanResponse borrowBook(long bookId, LoanRequest request) {
        return LoanResponse.from(loans.save(new Loan(findBook(bookId), request.borrower())));
    }

    public LoanResponse returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return LoanResponse.from(loan);
    }

    private Book findBook(long id) {
        return books.findById(id)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }
}
