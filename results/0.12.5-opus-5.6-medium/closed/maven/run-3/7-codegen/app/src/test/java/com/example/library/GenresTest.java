package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.genre.Genre;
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
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Compares with catalog/genres.json itself, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private static final TypeReference<List<Map<String, Object>>> OBJECTS = new TypeReference<>() {
    };

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JsonMapper json;

    @Test
    void listsGenresInFileOrder() throws Exception {
        List<Map<String, Object>> expected = new ArrayList<>();
        for (Map<String, Object> genre : genresInFile()) {
            Map<String, Object> response = new LinkedHashMap<>();
            for (String key : List.of("code", "label", "shelf", "minAge")) {
                response.put(key, genre.get(key));
            }
            expected.add(response);
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(expected).isNotEmpty();
        assertThat(json.readValue(body, OBJECTS)).isEqualTo(expected);
    }

    @Test
    void enumHoldsRestriction() throws Exception {
        for (Map<String, Object> genre : genresInFile()) {
            assertThat(Genre.valueOf((String) genre.get("code")).isRestricted())
                    .isEqualTo(genre.getOrDefault("restricted", false));
        }
    }

    private List<Map<String, Object>> genresInFile() throws Exception {
        return json.readValue(Files.readAllBytes(Path.of("catalog/genres.json")), OBJECTS);
    }
}
