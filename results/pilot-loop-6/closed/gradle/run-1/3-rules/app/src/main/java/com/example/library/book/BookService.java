package com.example.library.book;

import com.example.library.MissingValueException;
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
    private final Validator validator;

    public BookService(BookRepository books, Validator validator) {
        this.books = books;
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
        return BookCsv.write(findAll());
    }

    /** Creates all the books of the CSV, or none of them if any is invalid. */
    @Transactional
    public ImportResponse importCsv(String csv) {
        List<CreateBookRequest> requests = BookCsv.read(csv);
        for (int i = 0; i < requests.size(); i++) {
            if (!validator.validate(requests.get(i)).isEmpty()) {
                throw new MissingValueException("Book " + (i + 1) + " has a missing or blank title or author");
            }
        }
        books.saveAll(requests.stream().map(r -> new Book(r.title(), r.author())).toList());
        return new ImportResponse(requests.size());
    }
}
