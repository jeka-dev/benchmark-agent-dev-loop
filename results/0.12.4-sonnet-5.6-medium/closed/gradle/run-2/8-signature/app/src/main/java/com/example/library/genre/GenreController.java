package com.example.library.genre;

import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    // values() keeps the order of the constants, which is the order of catalog/genres.json.
    @GetMapping("/genres")
    public List<GenreResponse> list() {
        return Arrays.stream(Genre.values())
                .map(genre -> new GenreResponse(genre.name(), genre.label(), genre.shelf(), genre.minAge()))
                .toList();
    }
}
