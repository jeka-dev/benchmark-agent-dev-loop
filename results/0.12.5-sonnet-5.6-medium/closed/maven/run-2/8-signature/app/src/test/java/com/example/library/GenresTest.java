package com.example.library;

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

@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    private MockMvc mvc;

    /** The expectation is read from the catalog, so that adding a genre does not require changing this test. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        JsonMapper json = JsonMapper.builder().build();
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : json.readTree(Files.readString(Path.of("catalog/genres.json")))) {
            expected.addObject()
                    .<ObjectNode>set("code", genre.get("code"))
                    .<ObjectNode>set("label", genre.get("label"))
                    .<ObjectNode>set("shelf", genre.get("shelf"))
                    .set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }
}
