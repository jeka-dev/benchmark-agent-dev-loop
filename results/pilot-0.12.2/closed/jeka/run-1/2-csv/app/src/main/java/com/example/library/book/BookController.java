package com.example.library.book;

import com.example.library.NotFoundException;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/books")
class BookController {

    private final BookRepository books;

    BookController(BookRepository books) {
        this.books = books;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookResponse create(@Valid @RequestBody CreateBookRequest request) {
        return BookResponse.of(books.save(new Book(request.title(), request.author())));
    }

    @GetMapping
    List<BookResponse> list() {
        return books.findAll(Sort.by("id")).stream().map(BookResponse::of).toList();
    }

    @GetMapping("/{id}")
    BookResponse get(@PathVariable Long id) {
        return books.findById(id)
                .map(BookResponse::of)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

}
