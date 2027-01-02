package com.example.library.book;

import com.example.library.BadRequestException;
import com.example.library.NotFoundException;
import com.example.library.UnprocessableException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository books;
    private final BookCsv csv;
    private final Validator validator;

    public BookService(BookRepository books, BookCsv csv, Validator validator) {
        this.books = books;
        this.csv = csv;
        this.validator = validator;
    }

    @Transactional
    public BookResponse create(CreateBookRequest request) {
        return BookResponse.from(books.save(new Book(request.title(), request.author())));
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
        return csv.write(findAll());
    }

    /** Imports all the books, or none if any of them is invalid. */
    @Transactional
    public ImportResponse importCsv(String content) {
        List<CreateBookRequest> requests = csv.read(content);
        for (int i = 0; i < requests.size(); i++) {
            validate(requests.get(i), i + 1);
        }
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return new ImportResponse(requests.size());
    }

    private void validate(CreateBookRequest request, int position) {
        Set<ConstraintViolation<CreateBookRequest>> violations = validator.validate(request);
        if (violations.stream().anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank)) {
            throw new UnprocessableException("Book " + position + " has a missing or blank title or author");
        }
        if (!violations.isEmpty()) {
            throw new BadRequestException("Book " + position + " has a title or author over 255 characters");
        }
    }
}
