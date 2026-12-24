package com.example.library;

import java.util.List;
import java.util.stream.Stream;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Serves the genres of catalog/genres.json, from the enum that the build generates. */
@RestController
@RequestMapping("/genres")
public class GenreController {

    @GetMapping
    public List<GenreResponse> list() {
        return Stream.of(Genre.values()).map(GenreResponse::of).toList();
    }
}
