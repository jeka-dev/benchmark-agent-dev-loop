package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Expectations are read from the catalog, so that adding a genre does not require changing this test. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInItsOrder() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : catalog().values()) {
            ObjectNode entry = expected.addObject();
            entry.set("code", genre.get("code"));
            entry.set("label", genre.get("label"));
            entry.set("shelf", genre.get("shelf"));
            entry.set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }

    @Test
    void enumHoldsTheRestrictionOfEachGenre() throws Exception {
        for (JsonNode genre : catalog().values()) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).restricted())
                    .isEqualTo(genre.has("restricted") && genre.get("restricted").booleanValue());
        }
    }

    private JsonNode catalog() throws Exception {
        return json.readTree(Files.readAllBytes(Path.of("catalog/genres.json")));
    }
}
