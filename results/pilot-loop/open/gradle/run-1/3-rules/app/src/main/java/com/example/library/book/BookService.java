package com.example.library.book;

import com.example.library.error.BadRequestException;
import com.example.library.error.MissingValueException;
import com.example.library.error.NotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository books;
    private final BookCsv bookCsv;
    private final Validator validator;

    public BookService(BookRepository books, BookCsv bookCsv, Validator validator) {
        this.books = books;
        this.bookCsv = bookCsv;
        this.validator = validator;
    }

    @Transactional
    public BookResponse create(CreateBookRequest request) {
        return BookResponse.from(books.save(toBook(request)));
    }

    public List<BookResponse> findAll() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    public BookResponse findById(Long id) {
        return books.findById(id)
                .map(BookResponse::from)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    public String exportCsv() {
        return bookCsv.write(findAll());
    }

    /** Imports every book of the CSV, or none if any of them is invalid. */
    @Transactional
    public ImportResponse importCsv(String csv) {
        List<CreateBookRequest> requests = bookCsv.read(csv);
        validate(requests);
        books.saveAll(requests.stream().map(BookService::toBook).toList());
        return new ImportResponse(requests.size());
    }

    /** Applies the same rules as when creating a single book: a blank value outweighs any other error. */
    private void validate(List<CreateBookRequest> requests) {
        String otherError = null;
        for (int i = 0; i < requests.size(); i++) {
            for (ConstraintViolation<CreateBookRequest> violation : validator.validate(requests.get(i))) {
                String message = "Book %d: %s %s"
                        .formatted(i + 1, violation.getPropertyPath(), violation.getMessage());
                if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                    throw new MissingValueException(message);
                }
                if (otherError == null) {
                    otherError = message;
                }
            }
        }
        if (otherError != null) {
            throw new BadRequestException(otherError);
        }
    }

    private static Book toBook(CreateBookRequest request) {
        return new Book(request.title(), request.author());
    }
}
