package com.example.library.genre;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class GenreController {

    /** The constants of the enum are in the order of catalog/genres.json. */
    @GetMapping("/genres")
    List<GenreResponse> list() {
        return Arrays.stream(Genre.values()).map(GenreResponse::from).toList();
    }
}
