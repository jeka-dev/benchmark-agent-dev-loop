package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class GenreApiTest {

    @Autowired
    MockMvc mvc;

    /** Compared with the catalog itself, so that adding a genre does not break the test. */
    @Test
    void listsTheGenresOfTheCatalogInItsOrder() throws Exception {
        var mapper = new JsonMapper();
        ArrayNode expected = mapper.createArrayNode();
        for (JsonNode genre : mapper.readTree(Path.of("catalog/genres.json").toFile())) {
            ObjectNode response = expected.addObject();
            response.set("code", genre.get("code"));
            response.set("label", genre.get("label"));
            response.put("shelf", genre.get("shelf").asInt());
            if (genre.has("minAge")) {
                response.put("minAge", genre.get("minAge").asInt());
            } else {
                response.putNull("minAge");
            }
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }
}
