package com.example.library;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    private final GenreMapper mapper;

    public GenreController(GenreMapper mapper) {
        this.mapper = mapper;
    }

    /** The constants of an enum are in the order of their declaration, which is that of genres.json. */
    @GetMapping("/genres")
    public List<GenreResponse> listGenres() {
        return mapper.toResponses(List.of(Genre.values()));
    }
}
