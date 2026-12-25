package com.example.library.book;

import com.example.library.error.NotFoundException;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository books;
    private final BookMapper bookMapper;
    private final BookCsv bookCsv;

    BookService(BookRepository books, BookMapper bookMapper, BookCsv bookCsv) {
        this.books = books;
        this.bookMapper = bookMapper;
        this.bookCsv = bookCsv;
    }

    @Transactional
    public BookResponse create(BookRequest request) {
        return bookMapper.toResponse(books.save(new Book(request.title(), request.author())));
    }

    public List<BookResponse> findAll() {
        return bookMapper.toResponses(books.findAll(Sort.by("id")));
    }

    public BookResponse findById(Long id) {
        return books.findById(id)
                .map(bookMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    public String exportCsv() {
        return bookCsv.write(findAll());
    }

    /** Imports all the books, or none of them if any is invalid. */
    @Transactional
    public ImportResponse importCsv(String csv) {
        List<Book> imported = bookCsv.read(csv).stream()
                .map(request -> new Book(request.title(), request.author()))
                .toList();
        books.saveAll(imported);
        return new ImportResponse(imported.size());
    }
}
