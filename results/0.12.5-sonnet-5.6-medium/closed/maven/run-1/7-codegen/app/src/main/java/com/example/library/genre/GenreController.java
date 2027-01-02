package com.example.library.genre;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    private final GenreMapper mapper;

    public GenreController(GenreMapper mapper) {
        this.mapper = mapper;
    }

    @GetMapping("/genres")
    public List<GenreResponse> list() {
        // values() keeps the order of declaration, which is the order of genres.json
        return mapper.toResponses(List.of(Genre.values()));
    }
}
