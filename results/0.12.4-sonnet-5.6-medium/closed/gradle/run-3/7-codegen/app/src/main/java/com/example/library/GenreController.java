package com.example.library;

import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    public record GenreResponse(String code, String label, int shelf, Integer minAge) {
    }

    @GetMapping("/genres")
    public List<GenreResponse> list() {
        // values() keeps the order of declaration, which is the order of genres.json.
        return Arrays.stream(Genre.values())
                .map(genre -> new GenreResponse(genre.name(), genre.label(), genre.shelf(), genre.minAge()))
                .toList();
    }
}
