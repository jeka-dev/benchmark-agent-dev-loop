package com.example.library.genre;

import java.util.List;
import java.util.stream.Stream;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Serves the {@link Genre} enum, which the build generates from catalog/genres.json. */
@RestController
public class GenreController {

    @GetMapping("/genres")
    public List<GenreResponse> list() {
        return Stream.of(Genre.values())
                .map(genre -> new GenreResponse(
                        genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge()))
                .toList();
    }
}
