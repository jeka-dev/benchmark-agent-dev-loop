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

    public BookService(BookRepository books) {
        this.books = books;
    }

    @Transactional
    public BookResponse create(CreateBookRequest request) {
        return BookResponse.from(books.save(new Book(request.title(), request.author())));
    }

    /** Creates all the books, or none of them if one fails. */
    @Transactional
    public int createAll(List<CreateBookRequest> requests) {
        return books.saveAll(requests.stream()
                .map(request -> new Book(request.title(), request.author()))
                .toList()).size();
    }

    public List<BookResponse> findAll() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::from).toList();
    }

    public BookResponse findById(Long id) {
        return books.findById(id)
                .map(BookResponse::from)
                .orElseThrow(() -> new NotFoundException("Book %d not found".formatted(id)));
    }
}
