package com.example.library;

import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    @GetMapping("/genres")
    public List<GenreResponse> listGenres() {
        return Arrays.stream(Genre.values())
                .map(genre -> new GenreResponse(genre.name(), genre.label(), genre.shelf(), genre.minAge()))
                .toList();
    }
}
