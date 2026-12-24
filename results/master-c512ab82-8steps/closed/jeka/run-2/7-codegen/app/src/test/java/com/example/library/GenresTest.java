package com.example.library;

import com.example.library.genre.Genre;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Compares with the content of catalog/genres.json, so that adding a genre doesn't require to change the tests. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void listGenres_returnsGenresOfCatalogInOrder() throws Exception {
        ArrayNode expected = jsonMapper.createArrayNode();
        for (JsonNode genre : readCatalog()) {
            JsonNode minAge = genre.get("minAge");
            expected.addObject()
                    .put("code", genre.get("code").stringValue())
                    .put("label", genre.get("label").stringValue())
                    .put("shelf", genre.get("shelf").intValue()) // the schema accepts 2.0 as an integer
                    .put("minAge", minAge == null ? null : minAge.intValue());
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertEquals(expected, jsonMapper.readTree(body));
    }

    @Test
    void genre_holdsRestriction() {
        for (JsonNode genre : readCatalog()) {
            assertEquals(genre.path("restricted").asBoolean(false),
                    Genre.valueOf(genre.get("code").stringValue()).isRestricted());
        }
    }

    private JsonNode readCatalog() {
        return jsonMapper.readTree(Path.of("catalog/genres.json"));
    }
}
