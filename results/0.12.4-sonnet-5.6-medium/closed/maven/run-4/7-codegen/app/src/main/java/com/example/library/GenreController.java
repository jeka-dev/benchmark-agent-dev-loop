package com.example.library;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    record GenreDto(String code, String label, int shelf, Integer minAge) {
        static GenreDto of(Genre genre) {
            return new GenreDto(genre.name(), genre.label(), genre.shelf(), genre.minAge());
        }
    }

    @GetMapping("/genres")
    List<GenreDto> listGenres() {
        return Arrays.stream(Genre.values()).map(GenreDto::of).toList();
    }
}
