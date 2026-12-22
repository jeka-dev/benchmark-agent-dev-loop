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
        return BookResponse.from(books.save(new Book(request.title(), request.author())));
    }

    /** Imports all the books, or none if any of them is invalid. */
    @Transactional
    public ImportResponse importCsv(byte[] csv) {
        List<BookRequest> requests = BookCsv.read(csv);
        for (int i = 0; i < requests.size(); i++) {
            if (!validator.validate(requests.get(i)).isEmpty()) {
                throw new BadRequestException(
                        "Book %d: title and author must not be blank nor exceed 255 characters".formatted(i + 1));
            }
        }
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return new ImportResponse(requests.size());
    }

    public byte[] exportCsv() {
        return BookCsv.write(findAll());
    }

    public List<BookResponse> findAll() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    public BookResponse findById(Long id) {
        return books.findById(id)
                .map(BookResponse::from)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }
}
