package com.example.library;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    /** In the order of the constants, which is the order of catalog/genres.json. */
    @GetMapping("/genres")
    public List<GenreResponse> listGenres() {
        return Arrays.stream(Genre.values())
                .map(g -> new GenreResponse(g.name(), g.getLabel(), g.getShelf(), g.getMinAge()))
                .toList();
    }
}
