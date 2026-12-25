package org.example.library;

import java.util.List;
import java.util.stream.Stream;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    @GetMapping("/genres")
    public List<GenreDto> listGenres() {
        return Stream.of(Genre.values()).map(GenreDto::of).toList();
    }
}
