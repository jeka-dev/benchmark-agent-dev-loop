package com.example.library.genre;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    @GetMapping("/genres")
    public List<GenreResponse> findAll() {
        return Arrays.stream(Genre.values()).map(GenreResponse::from).toList();
    }
}
