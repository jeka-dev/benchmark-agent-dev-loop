package library;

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

    BookResponse createBook(String title, String author) {
        return BookResponse.of(books.save(new Book(title, author)));
    }

    /** Creates all the books, or none if one fails. */
    void createBooks(List<BookRequest> requests) {
        books.saveAll(requests.stream().map(request -> new Book(request.title(), request.author())).toList());
    }

    @Transactional(readOnly = true)
    List<BookResponse> listBooks() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::of).toList();
    }

    @Transactional(readOnly = true)
    BookResponse getBook(long id) {
        return BookResponse.of(findBook(id));
    }

    LoanResponse borrowBook(long bookId, String borrower) {
        return LoanResponse.of(loans.save(new Loan(findBook(bookId), borrower)));
    }

    LoanResponse returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.markReturned();
        return LoanResponse.of(loan);
    }

    private Book findBook(long id) {
        return books.findById(id)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

}
