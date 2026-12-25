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

    @GetMapping("/genres")
    List<GenreResponse> list() {
        // values() is in declaration order, which is the order of catalog/genres.json
        return Arrays.stream(Genre.values()).map(mapper::toResponse).toList();
    }
}
