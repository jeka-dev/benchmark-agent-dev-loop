package com.example.library.genre;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The Genre enum is generated at build time from catalog/genres.json. */
@RestController
public class GenreController {

    record GenreResponse(String code, String label, int shelf, Integer minAge) {
    }

    @GetMapping("/genres")
    List<GenreResponse> list() {
        return Arrays.stream(Genre.values())
                .map(genre -> new GenreResponse(genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge()))
                .toList();
    }
}
