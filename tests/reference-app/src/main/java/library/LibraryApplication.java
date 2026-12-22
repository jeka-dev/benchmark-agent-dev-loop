package library;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Reference application: only used to check that the acceptance test accepts a correct API. */
@SpringBootApplication
public class LibraryApplication {
    public static void main(String[] args) {
        SpringApplication.run(LibraryApplication.class, args);
    }
}

@Entity
class Book {
    @Id @GeneratedValue public Long id;
    public String title;
    public String author;
    public boolean available = true;
}

@Entity
class Loan {
    @Id @GeneratedValue public Long id;
    public Long bookId;
    public String borrower;
    public boolean returned;
}

interface Books extends JpaRepository<Book, Long> {}

interface Loans extends JpaRepository<Loan, Long> {}

record NewBook(@NotBlank String title, @NotBlank String author) {}

record NewLoan(@NotBlank String borrower) {}

@RestController
@Transactional
class LibraryController {
    private final Books books;
    private final Loans loans;

    LibraryController(Books books, Loans loans) {
        this.books = books;
        this.loans = loans;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public Book create(@Valid @RequestBody NewBook request) {
        Book book = new Book();
        book.title = request.title();
        book.author = request.author();
        return books.save(book);
    }

    @GetMapping("/books")
    public List<Book> list() {
        return books.findAll();
    }

    @GetMapping("/books/{id}")
    public Book get(@PathVariable("id") Long id) {
        return books.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public Loan borrow(@PathVariable("id") Long id, @Valid @RequestBody NewLoan request) {
        Book book = get(id);
        if (!book.available) throw new ResponseStatusException(HttpStatus.CONFLICT);
        book.available = false;
        Loan loan = new Loan();
        loan.bookId = id;
        loan.borrower = request.borrower();
        return loans.save(loan);
    }

    @PostMapping("/loans/{id}/return")
    public Loan giveBack(@PathVariable("id") Long id) {
        Loan loan = loans.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (loan.returned) throw new ResponseStatusException(HttpStatus.CONFLICT);
        loan.returned = true;
        get(loan.bookId).available = true;
        return loan;
    }
}
