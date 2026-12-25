package com.example.library;

import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenreController {

    @GetMapping("/genres")
    public List<GenreDto> list() {
        return Arrays.stream(Genre.values()).map(GenreDto::from).toList();
    }
}
