package com.example.library.genre;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class GenreController {

    @GetMapping("/genres")
    List<GenreResponse> list() {
        return Arrays.stream(Genre.values()).map(GenreResponse::of).toList();
    }
}
