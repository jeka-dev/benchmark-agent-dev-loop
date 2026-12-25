package com.example.library;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class GenreController {

    private final GenreMapper genreMapper;

    GenreController(GenreMapper genreMapper) {
        this.genreMapper = genreMapper;
    }

    @GetMapping("/genres")
    List<GenreDto> listGenres() {
        return genreMapper.toDtos(Genre.values());
    }
}
