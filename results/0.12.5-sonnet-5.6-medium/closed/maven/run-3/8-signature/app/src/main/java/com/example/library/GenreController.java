package com.example.library;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    private final GenreMapper mapper;

    public GenreController(GenreMapper mapper) {
        this.mapper = mapper;
    }

    /** The genres, in the order of the catalog file, which is the order of the enum constants. */
    @GetMapping("/genres")
    public List<GenreResponse> listGenres() {
        return Arrays.stream(Genre.values()).map(mapper::toResponse).toList();
    }
}
