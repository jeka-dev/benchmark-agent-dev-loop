package com.example.library;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Exposes the {@code Genre} enum, which the build generates from catalog/genres.json. */
@RestController
@RequestMapping("/genres")
public class GenreController {

    @GetMapping
    public List<GenreResponse> list() {
        return Arrays.stream(Genre.values()).map(GenreResponse::from).toList();
    }
}
