package com.example.library;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    /** The constants of the enum are in the order of catalog/genres.json. */
    @GetMapping("/genres")
    public List<GenreResponse> listGenres() {
        return Arrays.stream(Genre.values())
                .map(genre -> new GenreResponse(
                        genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge()))
                .toList();
    }
}
