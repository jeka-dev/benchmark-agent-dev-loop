package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.genre.Genre;
import com.jayway.jsonpath.JsonPath;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Compares the application with catalog/genres.json, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void listsGenresInFileOrder() throws Exception {
        List<Map<String, Object>> expected = new ArrayList<>();
        for (Map<String, Object> genre : genresInFile()) {
            Map<String, Object> response = new LinkedHashMap<>();
            for (String field : List.of("code", "label", "shelf", "minAge")) {
                response.put(field, genre.get(field));
            }
            expected.add(response);
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsByteArray();

        List<Map<String, Object>> actual = JsonPath.read(new String(body, "UTF-8"), "$");
        assertThat(actual).isNotEmpty().isEqualTo(expected);
    }

    @Test
    void enumHoldsWhetherGenreIsRestricted() throws Exception {
        for (Map<String, Object> genre : genresInFile()) {
            assertThat(Genre.valueOf((String) genre.get("code")).isRestricted())
                    .isEqualTo(genre.getOrDefault("restricted", false));
        }
    }

    private static List<Map<String, Object>> genresInFile() throws Exception {
        List<Map<String, Object>> genres = JsonPath.read(Files.readString(Path.of("catalog", "genres.json")), "$");
        // For JSON Schema 12.0 is an integer too.
        genres.forEach(genre -> genre.replaceAll((field, value) -> value instanceof Number n ? n.intValue() : value));
        return genres;
    }
}
