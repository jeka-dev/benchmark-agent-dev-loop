package com.example.library.book;

import com.example.library.NotFoundException;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository books;
    private final BookCsv csv;

    public BookService(BookRepository books, BookCsv csv) {
        this.books = books;
        this.csv = csv;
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

    /** Imports every book or, if any line is invalid, none of them. */
    @Transactional
    public ImportResponse importCsv(String content) {
        List<Book> imported = csv.read(content).stream()
                .map(request -> new Book(request.title(), request.author()))
                .toList();
        books.saveAll(imported);
        return new ImportResponse(imported.size());
    }
}
