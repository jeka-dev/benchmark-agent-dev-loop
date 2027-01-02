package com.example.library.genre;

import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    public record GenreResponse(String code, String label, int shelf, Integer minAge) {

        static GenreResponse from(Genre genre) {
            return new GenreResponse(genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge());
        }
    }

    /** The enum constants are declared in the order of the catalog file. */
    @GetMapping("/genres")
    public List<GenreResponse> list() {
        return Arrays.stream(Genre.values()).map(GenreResponse::from).toList();
    }
}
