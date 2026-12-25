package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.genre.Genre;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Compares with the catalog itself, so that adding a genre to it requires no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        List<Map<String, Object>> expected = new ArrayList<>();
        for (Map<String, Object> genre : catalog()) {
            Map<String, Object> response = new HashMap<>();
            for (String key : List.of("code", "label", "shelf", "minAge")) {
                response.put(key, genre.get(key));
            }
            expected.add(response);
        }

        String json = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(JsonPath.<List<Map<String, Object>>>read(json, "$")).isNotEmpty().isEqualTo(expected);
    }

    @Test
    void enumTellsWhichGenresAreRestricted() throws Exception {
        for (Map<String, Object> genre : catalog()) {
            assertThat(Genre.valueOf((String) genre.get("code")).isRestricted())
                    .isEqualTo(genre.getOrDefault("restricted", false));
        }
    }

    private static List<Map<String, Object>> catalog() throws Exception {
        return JsonPath.read(Files.readString(Path.of("catalog/genres.json")), "$");
    }
}
