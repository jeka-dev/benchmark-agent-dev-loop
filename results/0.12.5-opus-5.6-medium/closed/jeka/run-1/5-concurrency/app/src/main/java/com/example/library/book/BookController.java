package com.example.library.book;

import com.example.library.error.BadRequestException;
import com.example.library.error.MissingValueException;
import com.example.library.error.NotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
class BookController {

    private final BookRepository books;
    private final BookMapper mapper;
    private final Validator validator;

    BookController(BookRepository books, BookMapper mapper, Validator validator) {
        this.books = books;
        this.mapper = mapper;
        this.validator = validator;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody BookRequest request) {
        return mapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    @GetMapping
    List<BookResponse> list() {
        return mapper.toResponses(books.findAll(Sort.by("id")));
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable long id) {
        return books.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    String exportCsv() {
        return BookCsv.write(books.findAll(Sort.by("id")));
    }

    /** All or nothing: every line is validated before the first book is saved, in a single transaction. */
    @PostMapping(path = "/import", consumes = "text/csv", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importCsv(@RequestBody String csv) {
        List<BookRequest> requests = BookCsv.read(csv);
        for (int i = 0; i < requests.size(); i++) {
            validate(requests.get(i), "Book " + (i + 1));
        }
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return new ImportResponse(requests.size());
    }

    private void validate(BookRequest request, String label) {
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(request);
        for (ConstraintViolation<BookRequest> violation : violations) {
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new MissingValueException(message(label, violation));
            }
        }
        for (ConstraintViolation<BookRequest> violation : violations) {
            throw new BadRequestException(message(label, violation));
        }
    }

    private static String message(String label, ConstraintViolation<?> violation) {
        return label + ": " + violation.getPropertyPath() + " " + violation.getMessage();
    }
}
