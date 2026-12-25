package com.example.library;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    private final GenreMapper genreMapper;

    public GenreController(GenreMapper genreMapper) {
        this.genreMapper = genreMapper;
    }

    /** The genres, in the order of the catalog. */
    @GetMapping("/genres")
    List<GenreDto> listGenres() {
        return genreMapper.toDtos(List.of(Genre.values()));
    }
}
