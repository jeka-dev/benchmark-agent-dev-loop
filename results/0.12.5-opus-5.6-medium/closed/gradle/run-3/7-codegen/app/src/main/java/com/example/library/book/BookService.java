package com.example.library.book;

import com.example.library.BadRequestException;
import com.example.library.NotFoundException;
import com.example.library.UnprocessableContentException;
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

    public BookService(BookRepository books, BookMapper mapper, Validator validator) {
        this.books = books;
        this.mapper = mapper;
        this.validator = validator;
    }

    @Transactional
    public BookResponse create(CreateBookRequest request) {
        return mapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books, or none of them if any is invalid. */
    @Transactional
    public int createAll(List<CreateBookRequest> requests) {
        for (int i = 0; i < requests.size(); i++) {
            rejectIfInvalid(i + 1, requests.get(i));
        }
        return books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList()).size();
    }

    private void rejectIfInvalid(int position, CreateBookRequest request) {
        String otherProblem = null;
        for (var violation : validator.validate(request)) {
            String problem = "Book " + position + ": " + violation.getPropertyPath() + " " + violation.getMessage();
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new UnprocessableContentException(problem);
            }
            otherProblem = problem;
        }
        if (otherProblem != null) {
            throw new BadRequestException(otherProblem);
        }
    }

    public List<BookResponse> findAll() {
        return mapper.toResponses(books.findAll(Sort.by("id")));
    }

    public BookResponse findById(Long id) {
        return books.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }
}
