package org.example.library;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Compares with catalog/genres.json, so that adding a genre there needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = new JsonMapper();

    @Autowired
    MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : json.readTree(Files.readString(Path.of("catalog/genres.json")))) {
            expected.addObject()
                    .put("code", genre.get("code").stringValue())
                    .put("label", genre.get("label").stringValue())
                    .put("shelf", genre.get("shelf").intValue())
                    .put("minAge", genre.has("minAge") ? (Integer) genre.get("minAge").intValue() : null);
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertEquals(expected, json.readTree(new String(body, StandardCharsets.UTF_8)));
    }
}
