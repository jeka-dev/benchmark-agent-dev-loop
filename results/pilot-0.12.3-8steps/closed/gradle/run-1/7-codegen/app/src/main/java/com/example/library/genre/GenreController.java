package com.example.library.genre;

import java.util.Arrays;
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
    List<GenreResponse> findAll() {
        return Arrays.stream(Genre.values()).map(genreMapper::toResponse).toList();
    }
}
