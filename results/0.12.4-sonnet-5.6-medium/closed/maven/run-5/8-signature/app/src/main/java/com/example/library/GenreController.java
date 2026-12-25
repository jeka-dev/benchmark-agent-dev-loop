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

    @GetMapping("/genres")
    public List<GenreResponse> listGenres() {
        return genreMapper.toResponses(List.of(Genre.values()));
    }
}
