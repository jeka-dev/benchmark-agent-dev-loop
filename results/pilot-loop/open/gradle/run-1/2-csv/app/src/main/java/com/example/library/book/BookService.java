package com.example.library.book;

import com.example.library.error.BadRequestException;
import com.example.library.error.NotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Set;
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
        for (int i = 0; i < requests.size(); i++) {
            validate(requests.get(i), i + 1);
        }
        books.saveAll(requests.stream().map(BookService::toBook).toList());
        return new ImportResponse(requests.size());
    }

    /** Applies the same rules as when creating a single book. */
    private void validate(CreateBookRequest request, int position) {
        Set<ConstraintViolation<CreateBookRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            ConstraintViolation<CreateBookRequest> violation = violations.iterator().next();
            throw new BadRequestException("Book %d: %s %s"
                    .formatted(position, violation.getPropertyPath(), violation.getMessage()));
        }
    }

    private static Book toBook(CreateBookRequest request) {
        return new Book(request.title(), request.author());
    }
}
