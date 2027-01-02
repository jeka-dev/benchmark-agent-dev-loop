package com.example.library;

import java.util.List;
import java.util.stream.Stream;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    @GetMapping("/genres")
    List<GenreDto> list() {
        return Stream.of(Genre.values()).map(GenreDto::from).toList();
    }
}
