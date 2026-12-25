package com.example.library;

import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    /** In the order of the constants, which is that of catalog/genres.json. */
    @GetMapping("/genres")
    List<GenreDto> list() {
        return Arrays.stream(Genre.values())
                .map(genre -> new GenreDto(genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge()))
                .toList();
    }
}
