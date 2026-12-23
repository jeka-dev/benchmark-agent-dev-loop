package com.example.library;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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

    private final LibraryService library;

    private final BookMapper mapper;

    BookController(LibraryService library, BookMapper mapper) {
        this.library = library;
        this.mapper = mapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookDto create(@Valid @RequestBody CreateBookRequest request) {
        return mapper.toDto(library.createBook(request.title(), request.author()));
    }

    @GetMapping
    List<BookDto> list() {
        return mapper.toDtos(library.listBooks());
    }

    @GetMapping("/{id}")
    BookDto get(@PathVariable long id) {
        return mapper.toDto(library.getBook(id));
    }

    @GetMapping(path = "/export", produces = "text/csv;charset=UTF-8")
    String exportCsv() {
        return BookCsv.write(library.listBooks());
    }

    @PostMapping(path = "/import", consumes = "text/csv")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importCsv(@RequestBody String csv) {
        return new ImportResponse(library.importBooks(BookCsv.read(csv)));
    }

    record ImportResponse(int imported) {
    }

    record CreateBookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
    }

}
