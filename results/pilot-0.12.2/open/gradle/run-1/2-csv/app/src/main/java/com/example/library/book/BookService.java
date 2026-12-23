package com.example.library.book;

import com.example.library.error.BadRequestException;
import com.example.library.error.NotFoundException;
import jakarta.validation.Validator;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository books;
    private final Validator validator;

    BookService(BookRepository books, Validator validator) {
        this.books = books;
        this.validator = validator;
    }

    @Transactional
    public BookResponse create(BookRequest request) {
        return BookResponse.from(books.save(toBook(request)));
    }

    /** Creates all the books, or none of them if any is invalid. */
    @Transactional
    public ImportResponse importAll(List<BookRequest> requests) {
        for (int i = 0; i < requests.size(); i++) {
            for (var violation : validator.validate(requests.get(i))) {
                throw new BadRequestException("Book %d: %s %s"
                        .formatted(i + 1, violation.getPropertyPath(), violation.getMessage()));
            }
        }
        books.saveAll(requests.stream().map(BookService::toBook).toList());
        return new ImportResponse(requests.size());
    }

    public List<BookResponse> findAll() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    public BookResponse findById(Long id) {
        return books.findById(id)
                .map(BookResponse::from)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    private static Book toBook(BookRequest request) {
        return new Book(request.title(), request.author());
    }
}
