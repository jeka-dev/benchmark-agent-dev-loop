package com.example.library;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Compares with the catalog itself, so that adding a genre doesn't require to change this test. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final JsonNode catalog = JSON.readTree(Path.of("catalog/genres.json").toFile());

    @Autowired
    private MockMvc mvc;

    @Test
    void listsGenresOfTheCatalogInOrder() throws Exception {
        ArrayNode expected = JSON.createArrayNode();
        for (JsonNode genre : catalog) {
            ObjectNode dto = expected.addObject();
            dto.set("code", genre.get("code"));
            dto.set("label", genre.get("label"));
            dto.put("shelf", genre.get("shelf").intValue());   // the schema accepts 12.0 too
            dto.put("minAge", genre.has("minAge") ? (Integer) genre.get("minAge").intValue() : null);
        }
        assertFalse(expected.isEmpty());

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertEquals(expected, JSON.readTree(body));
    }

    @Test
    void enumHoldsTheRestriction() {
        for (JsonNode genre : catalog) {
            boolean restricted = genre.has("restricted") && genre.get("restricted").booleanValue();
            assertEquals(restricted, Genre.valueOf(genre.get("code").stringValue()).isRestricted());
        }
    }
}
