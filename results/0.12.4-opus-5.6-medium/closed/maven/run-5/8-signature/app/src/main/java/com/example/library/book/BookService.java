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
    private final BookMapper mapper;
    private final BookCsv csv;

    public BookService(BookRepository books, BookMapper mapper, BookCsv csv) {
        this.books = books;
        this.mapper = mapper;
        this.csv = csv;
    }

    @Transactional
    public BookResponse create(CreateBookRequest request) {
        return mapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    public List<BookResponse> findAll() {
        return mapper.toResponses(books.findAll(Sort.by("id")));
    }

    public BookResponse findById(Long id) {
        return books.findById(id)
                .map(mapper::toResponse)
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
