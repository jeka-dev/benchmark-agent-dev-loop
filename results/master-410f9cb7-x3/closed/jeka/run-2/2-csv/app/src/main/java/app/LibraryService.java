package app;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
class LibraryService {

    private final BookRepository books;

    private final LoanRepository loans;

    LibraryService(BookRepository books, LoanRepository loans) {
        this.books = books;
        this.loans = loans;
    }

    @Transactional
    public Book createBook(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Creates all the books, or none if one fails. */
    @Transactional
    public int createBooks(List<Book> newBooks) {
        return books.saveAll(newBooks).size();
    }

    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    public Book getBook(long id) {
        return books.findById(id)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    @Transactional
    public Loan borrowBook(long bookId, String borrower) {
        return loans.save(new Loan(getBook(bookId), borrower));
    }

    @Transactional
    public Loan returnLoan(long loanId) {
        Loan loan = loans.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        loan.giveBack();
        return loan;
    }

}
