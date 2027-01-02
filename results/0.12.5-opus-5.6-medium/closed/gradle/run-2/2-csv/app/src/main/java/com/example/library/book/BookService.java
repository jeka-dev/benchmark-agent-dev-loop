package com.example.library.book;

import com.example.library.BadRequestException;
import com.example.library.NotFoundException;
import jakarta.validation.Validator;
import java.util.List;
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
            if (!validator.validate(requests.get(i)).isEmpty()) {
                throw new BadRequestException("Book " + (i + 1)
                        + " is invalid: title and author must not be blank or exceed 255 characters");
            }
        }
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return new ImportResponse(requests.size());
    }
}
