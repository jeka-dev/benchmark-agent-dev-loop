package com.example.library.book;

import java.util.List;

import com.example.library.error.NotFoundException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository books;
    private final BookCsv bookCsv;

    BookService(BookRepository books, BookCsv bookCsv) {
        this.books = books;
        this.bookCsv = bookCsv;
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
        return bookCsv.write(findAll());
    }

    /** Imports all the books, or none of them if any line is invalid. */
    @Transactional
    public ImportResponse importCsv(String csv) {
        List<Book> imported = bookCsv.read(csv).stream()
                .map(book -> new Book(book.title(), book.author()))
                .toList();
        books.saveAll(imported);
        return new ImportResponse(imported.size());
    }
}
