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

    /** Lists the genres in the order of the catalog, which is the order of the enum constants. */
    @GetMapping("/genres")
    public List<GenreResponse> listGenres() {
        return genreMapper.toResponses(List.of(Genre.values()));
    }
}
