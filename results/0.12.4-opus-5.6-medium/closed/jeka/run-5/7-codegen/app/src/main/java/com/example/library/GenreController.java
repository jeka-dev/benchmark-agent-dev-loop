package com.example.library;

import java.util.List;
import java.util.stream.Stream;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lists the genres of catalog/genres.json: the build generates the Genre enum from this file. */
@RestController
public class GenreController {

    @GetMapping("/genres")
    public List<GenreDto> listGenres() {
        return Stream.of(Genre.values())
                .map(genre -> new GenreDto(genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge()))
                .toList();
    }
}
