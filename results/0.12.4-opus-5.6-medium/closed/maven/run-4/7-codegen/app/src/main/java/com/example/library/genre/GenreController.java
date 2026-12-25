package com.example.library.genre;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/genres")
public class GenreController {

    @GetMapping
    public List<GenreResponse> list() {
        return Arrays.stream(Genre.values()).map(GenreResponse::from).toList();
    }
}
