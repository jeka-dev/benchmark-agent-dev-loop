package org.example.library;

import java.util.List;
import java.util.stream.Stream;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    record GenreDto(String code, String label, int shelf, Integer minAge) {

        static GenreDto of(Genre genre) {
            return new GenreDto(genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge());
        }
    }

    @GetMapping("/genres")
    List<GenreDto> listGenres() {
        return Stream.of(Genre.values()).map(GenreDto::of).toList();
    }
}
