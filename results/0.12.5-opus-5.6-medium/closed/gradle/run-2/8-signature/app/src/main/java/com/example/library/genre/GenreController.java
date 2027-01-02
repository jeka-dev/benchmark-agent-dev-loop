package com.example.library.genre;

import java.util.List;
import java.util.stream.Stream;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    @GetMapping("/genres")
    public List<GenreResponse> findAll() {
        return Stream.of(Genre.values()).map(GenreResponse::from).toList();
    }
}
