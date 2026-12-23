package library;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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

    /** Adds all the books, or none if one of them fails. */
    public void addBooks(List<Book> newBooks) {
        books.saveAll(newBooks);
    }

    @Transactional(readOnly = true)
    public List<Book> listBooks() {
        return books.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Book getBook(long id) {
        return books.findById(id).orElseThrow(() -> bookNotFound(id));
    }

    public Loan borrowBook(long bookId, String borrower) {
        Book book = books.findForUpdateById(bookId).orElseThrow(() -> bookNotFound(bookId));
        if (!book.isAvailable()) {
            throw new ConflictException("Book " + bookId + " is already on loan");
        }
        return loans.save(new Loan(book, borrower));
    }

    public Loan returnLoan(long loanId) {
        Loan loan = loans.findForUpdateById(loanId)
                .orElseThrow(() -> new NotFoundException("Loan " + loanId + " not found"));
        if (loan.isReturned()) {
            throw new ConflictException("Loan " + loanId + " is already returned");
        }
        loan.close();
        return loan;
    }

    private static NotFoundException bookNotFound(long id) {
        return new NotFoundException("Book " + id + " not found");
    }

}
