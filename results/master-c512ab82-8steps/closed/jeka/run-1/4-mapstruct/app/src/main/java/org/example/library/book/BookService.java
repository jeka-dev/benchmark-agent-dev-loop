package org.example.library.book;

import java.util.List;
import org.example.library.NotFoundException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository books;

    public BookService(BookRepository books) {
        this.books = books;
    }

    @Transactional
    public Book create(String title, String author) {
        return books.save(new Book(title, author));
    }

    /** Creates all the books, or none if one fails. */
    @Transactional
    public void createAll(List<BookRequest> requests) {
        books.saveAll(requests.stream().map(request -> new Book(request.title(), request.author())).toList());
    }

    public List<Book> list() {
        return books.findAll(Sort.by("id"));
    }

    public Book get(long id) {
        return books.findById(id).orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }
}
