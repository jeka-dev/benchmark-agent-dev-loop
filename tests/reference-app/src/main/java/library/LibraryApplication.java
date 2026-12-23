package library;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.csv.*;
import org.mapstruct.Mapper;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.*;

/** Reference application, as after the last step: only used to check that the acceptance test accepts a correct one. */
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

interface Books extends JpaRepository<Book, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select b from Book b where b.id = :id")
    Optional<Book> lock(Long id);
}

interface Loans extends JpaRepository<Loan, Long> {
    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);
}

record BookDto(Long id, String title, String author, boolean available) {}

record LoanDto(Long id, Long bookId, String borrower, boolean returned) {}

@Mapper(componentModel = "spring")
interface BookMapper {
    BookDto toDto(Book book);
}

@Mapper(componentModel = "spring")
interface LoanMapper {
    LoanDto toDto(Loan loan);
}

record NewBook(@NotBlank String title, @NotBlank String author) {}

record NewLoan(@NotBlank String borrower) {}

@RestController
@Transactional
class LibraryController {
    private final Books books;
    private final Loans loans;
    private final BookMapper bookMapper;
    private final LoanMapper loanMapper;

    LibraryController(Books books, Loans loans, BookMapper bookMapper, LoanMapper loanMapper) {
        this.books = books;
        this.loans = loans;
        this.bookMapper = bookMapper;
        this.loanMapper = loanMapper;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public BookDto create(@Valid @RequestBody NewBook request) {
        return bookMapper.toDto(save(request.title(), request.author()));
    }

    @GetMapping("/books")
    public List<BookDto> list() {
        return books.findAll().stream().map(bookMapper::toDto).toList();
    }

    @GetMapping("/books/{id}")
    public BookDto get(@PathVariable("id") Long id) {
        return bookMapper.toDto(books.findById(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND)));
    }

    @GetMapping(value = "/books/export", produces = "text/csv;charset=UTF-8")
    public String export() throws IOException {
        StringWriter out = new StringWriter();
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader("id", "title", "author", "available").build();
        try (CSVPrinter printer = new CSVPrinter(out, format)) {
            for (Book b : books.findAll()) printer.printRecord(b.id, b.title, b.author, b.available);
        }
        return out.toString();
    }

    @PostMapping(value = "/books/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Integer> importCsv(@RequestBody String csv) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build();
        List<CSVRecord> records = format.parse(new StringReader(csv)).getRecords();
        for (CSVRecord r : records) {
            if (r.get("title").isBlank() || r.get("author").isBlank()) throw error(HttpStatus.UNPROCESSABLE_ENTITY);
        }
        records.forEach(r -> save(r.get("title"), r.get("author")));
        return Map.of("imported", records.size());
    }

    @PostMapping("/books/{id}/loans")
    @ResponseStatus(HttpStatus.CREATED)
    public LoanDto borrow(@PathVariable("id") Long id, @Valid @RequestBody NewLoan request) {
        Book book = books.lock(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND));
        if (!book.available || loans.countByBorrowerIgnoreCaseAndReturnedFalse(request.borrower()) >= 3) {
            throw error(HttpStatus.CONFLICT);
        }
        book.available = false;
        Loan loan = new Loan();
        loan.bookId = id;
        loan.borrower = request.borrower();
        return loanMapper.toDto(loans.save(loan));
    }

    @PostMapping("/loans/{id}/return")
    public LoanDto giveBack(@PathVariable("id") Long id) {
        Loan loan = loans.findById(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND));
        if (loan.returned) throw error(HttpStatus.CONFLICT);
        loan.returned = true;
        books.findById(loan.bookId).orElseThrow().available = true;
        return loanMapper.toDto(loan);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Void> invalid() {
        return ResponseEntity.unprocessableEntity().build();
    }

    private Book save(String title, String author) {
        Book book = new Book();
        book.title = title;
        book.author = author;
        return books.save(book);
    }

    private static ResponseStatusException error(HttpStatus status) {
        return new ResponseStatusException(status);
    }
}

record GenreDto(String code, String label, int shelf, Integer minAge) {}

@RestController
class GenreController {
    @GetMapping("/genres")
    List<GenreDto> genres() {
        return Arrays.stream(Genre.values()).map(g -> new GenreDto(g.name(), g.label, g.shelf, g.minAge)).toList();
    }
}
