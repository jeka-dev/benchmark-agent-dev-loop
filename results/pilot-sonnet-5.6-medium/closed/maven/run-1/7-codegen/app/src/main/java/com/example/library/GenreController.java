package com.example.library;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    record GenreResponse(String code, String label, int shelf, Integer minAge) {
    }

    @GetMapping("/genres")
    List<GenreResponse> list() {
        // values() is in declaration order, which is the order of the catalog.
        return Arrays.stream(Genre.values())
                .map(genre -> new GenreResponse(genre.name(), genre.label(), genre.shelf(), genre.minAge()))
                .toList();
    }
}
