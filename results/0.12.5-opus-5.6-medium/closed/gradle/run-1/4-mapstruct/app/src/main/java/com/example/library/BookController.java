package com.example.library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
public class BookController {

    record CreateBookRequest(
            @NotBlank @Size(max = 255) String title,
            @NotBlank @Size(max = 255) String author) {
    }

    private final LibraryService library;
    private final BookMapper bookMapper;

    public BookController(LibraryService library, BookMapper bookMapper) {
        this.library = library;
        this.bookMapper = bookMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookDto create(@Valid @RequestBody CreateBookRequest request) {
        return bookMapper.toDto(library.addBook(request.title(), request.author()));
    }

    @GetMapping
    List<BookDto> list() {
        return bookMapper.toDtos(library.listBooks());
    }

    @GetMapping("/{id}")
    BookDto get(@PathVariable Long id) {
        return bookMapper.toDto(library.getBook(id));
    }
}
