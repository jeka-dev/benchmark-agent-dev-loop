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

    Book addBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Adds all the books, or none if one of them can't be added. */
    List<Book> addBooks(List<Book> newBooks) {
        return books.saveAll(newBooks);
    }

    @Transactional(readOnly = true)
    List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("No book with id " + id));
    }

    Loan borrowBook(long bookId, String borrower) {
        return loans.save(new Loan(getBook(bookId), borrower));
    }

    Loan returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("No loan with id " + loanId));
        loan.giveBack();
        return loan;
    }

}
