package com.example.library.book;

import com.example.library.error.BadRequestException;
import com.example.library.error.MissingValueException;
import com.example.library.error.NotFoundException;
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
    private final BookMapper mapper;
    private final Validator validator;

    BookService(BookRepository books, BookMapper mapper, Validator validator) {
        this.books = books;
        this.mapper = mapper;
        this.validator = validator;
    }

    @Transactional
    public BookResponse create(BookRequest request) {
        return mapper.toResponse(books.save(toBook(request)));
    }

    /** Creates all the books, or none of them if any is invalid. */
    @Transactional
    public ImportResponse importAll(List<BookRequest> requests) {
        validate(requests);
        books.saveAll(requests.stream().map(BookService::toBook).toList());
        return new ImportResponse(requests.size());
    }

    public List<BookResponse> findAll() {
        return mapper.toResponses(books.findAll(Sort.by("id")));
    }

    public BookResponse findById(Long id) {
        return books.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    /** A missing or blank value anywhere takes precedence over the other problems, as for a single book. */
    private void validate(List<BookRequest> requests) {
        String otherProblem = null;
        for (int i = 0; i < requests.size(); i++) {
            for (var violation : validator.validate(requests.get(i))) {
                String problem = "Book %d: %s %s"
                        .formatted(i + 1, violation.getPropertyPath(), violation.getMessage());
                if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                    throw new MissingValueException(problem);
                }
                if (otherProblem == null) {
                    otherProblem = problem;
                }
            }
        }
        if (otherProblem != null) {
            throw new BadRequestException(otherProblem);
        }
    }

    private static Book toBook(BookRequest request) {
        return new Book(request.title(), request.author());
    }
}
