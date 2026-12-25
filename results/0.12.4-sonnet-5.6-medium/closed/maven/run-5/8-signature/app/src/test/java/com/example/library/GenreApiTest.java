package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Expectations come from genres.json, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenreApiTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    @Test
    void listsTheGenresOfTheFileInItsOrder() throws Exception {
        List<Map<String, Object>> expected = new ArrayList<>();
        for (JsonNode genre : genresFile()) {
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("code", genre.get("code").stringValue());
            response.put("label", genre.get("label").stringValue());
            response.put("shelf", genre.get("shelf").intValue());
            response.put("minAge", genre.has("minAge") ? genre.get("minAge").intValue() : null);
            expected.add(response);
        }

        // Strict: same order, no other property, and minAge present even when null.
        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(json.writeValueAsString(expected), JsonCompareMode.STRICT));
    }

    @Test
    void theEnumHoldsEveryValueOfTheFile() throws Exception {
        JsonNode genres = genresFile();
        assertThat(Genre.values()).hasSize(genres.size());
        for (JsonNode genre : genres) {
            Genre constant = Genre.valueOf(genre.get("code").stringValue());
            assertThat(constant.getLabel()).isEqualTo(genre.get("label").stringValue());
            assertThat(constant.getShelf()).isEqualTo(genre.get("shelf").intValue());
            assertThat(constant.isRestricted()).isEqualTo(genre.has("restricted") && genre.get("restricted").booleanValue());
            assertThat(constant.getMinAge()).isEqualTo(genre.has("minAge") ? genre.get("minAge").intValue() : null);
        }
    }

    private JsonNode genresFile() throws Exception {
        return json.readTree(Files.readString(Path.of(System.getProperty("genres.file", "catalog/genres.json"))));
    }
}
