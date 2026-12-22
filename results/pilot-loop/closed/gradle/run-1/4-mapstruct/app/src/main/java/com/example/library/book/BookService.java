package com.example.library.book;

import com.example.library.error.BadRequestException;
import com.example.library.error.MissingValueException;
import com.example.library.error.NotFoundException;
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
    private final BookMapper mapper;
    private final Validator validator;

    BookService(BookRepository books, BookMapper mapper, Validator validator) {
        this.books = books;
        this.mapper = mapper;
        this.validator = validator;
    }

    @Transactional
    public BookResponse create(BookRequest request) {
        return mapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** Imports all the books, or none if any of them is invalid. */
    @Transactional
    public ImportResponse importCsv(byte[] csv) {
        List<BookRequest> requests = BookCsv.read(csv);
        for (int i = 0; i < requests.size(); i++) {
            checkValid(requests.get(i), i + 1);
        }
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return new ImportResponse(requests.size());
    }

    private void checkValid(BookRequest request, int position) {
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(request);
        if (violations.stream().anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank)) {
            throw new MissingValueException("Book %d: title and author must not be blank".formatted(position));
        }
        if (!violations.isEmpty()) {
            throw new BadRequestException(
                    "Book %d: title and author must not exceed 255 characters".formatted(position));
        }
    }

    public byte[] exportCsv() {
        return BookCsv.write(findAll());
    }

    public List<BookResponse> findAll() {
        return books.findAll(Sort.by("id")).stream().map(mapper::toResponse).toList();
    }

    public BookResponse findById(Long id) {
        return books.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }
}
