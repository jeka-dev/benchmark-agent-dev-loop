package com.example.library;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Stream;

@RestController
class GenreController {

    /** The constants of the enum are in the order of catalog/genres.json. */
    @GetMapping("/genres")
    List<GenreDto> listGenres() {
        return Stream.of(Genre.values()).map(GenreDto::of).toList();
    }
}
