package com.example.library.book;

import com.example.library.error.BadRequestException;
import com.example.library.error.MissingValueException;
import com.example.library.error.NotFoundException;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository books;
    private final BookMapper bookMapper;
    private final Validator validator;

    BookService(BookRepository books, BookMapper bookMapper, Validator validator) {
        this.books = books;
        this.bookMapper = bookMapper;
        this.validator = validator;
    }

    @Transactional
    public BookResponse create(CreateBookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books, or none if any of them is invalid. */
    @Transactional
    public int importAll(List<CreateBookRequest> requests) {
        for (int i = 0; i < requests.size(); i++) {
            requireValid(requests.get(i), i + 1);
        }
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return requests.size();
    }

    public List<BookResponse> findAll() {
        return bookMapper.toResponses(books.findAll(Sort.by("id")));
    }

    public BookResponse findById(Long id) {
        return books.findById(id)
                .map(bookMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    private void requireValid(CreateBookRequest request, int position) {
        var violations = validator.validate(request);
        if (violations.isEmpty()) {
            return;
        }
        String message = "Book " + position + " of the import is invalid: " + violations.stream()
                .map(v -> v.getPropertyPath() + " " + v.getMessage())
                .sorted()
                .collect(Collectors.joining(", "));
        boolean missingValue = violations.stream()
                .anyMatch(v -> v.getConstraintDescriptor().getAnnotation() instanceof NotBlank);
        throw missingValue ? new MissingValueException(message) : new BadRequestException(message);
    }
}
