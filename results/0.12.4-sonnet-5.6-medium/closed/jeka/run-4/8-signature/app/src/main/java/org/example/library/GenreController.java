package org.example.library;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

@RestController
public class GenreController {

    private final GenreMapper mapper;

    public GenreController(GenreMapper mapper) {
        this.mapper = mapper;
    }

    /** In the order of the constants, which is the order of catalog/genres.json. */
    @GetMapping("/genres")
    List<GenreDto> listGenres() {
        return Arrays.stream(Genre.values()).map(mapper::toDto).toList();
    }
}
