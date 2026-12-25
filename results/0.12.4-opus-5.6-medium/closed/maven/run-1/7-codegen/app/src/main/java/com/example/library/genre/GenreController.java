package com.example.library.genre;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class GenreController {

    private final GenreMapper mapper;

    GenreController(GenreMapper mapper) {
        this.mapper = mapper;
    }

    @GetMapping("/genres")
    List<GenreResponse> findAll() {
        return Arrays.stream(Genre.values()).map(mapper::toResponse).toList();
    }
}
