package com.example.library;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    MockMvc mvc;

    /** Compares with the catalog itself, so that adding a genre doesn't require to change this test. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        JsonMapper json = JsonMapper.builder().build();
        JsonNode expected = json.readTree(Files.readString(Path.of("catalog/genres.json")));
        for (JsonNode node : expected) {
            ObjectNode genre = (ObjectNode) node;
            genre.remove("restricted");
            if (!genre.has("minAge")) {
                genre.putNull("minAge");
            }
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(json.writeValueAsString(expected), JsonCompareMode.STRICT));
    }
}
