package org.example.library.book;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.example.library.NotFoundException;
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

    record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

    private final BookRepository books;
    private final BookMapper mapper;

    BookController(BookRepository books, BookMapper mapper) {
        this.books = books;
        this.mapper = mapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookDto create(@Valid @RequestBody BookRequest request) {
        return mapper.toDto(books.save(new Book(request.title(), request.author())));
    }

    @GetMapping
    List<BookDto> list() {
        return mapper.toDtos(books.findAll(Sort.by("id")));
    }

    @GetMapping("/{id}")
    BookDto get(@PathVariable Long id) {
        return books.findById(id)
                .map(mapper::toDto)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }
}
