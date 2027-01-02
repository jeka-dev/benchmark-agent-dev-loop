package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Expectations come from the catalog itself, so that adding a genre requires no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper json;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        JsonNode catalog = json.readTree(Path.of("catalog", "genres.json").toFile());
        assertThat(catalog.size()).isPositive();
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : catalog) {
            ObjectNode node = expected.addObject();
            node.set("code", genre.get("code"));
            node.set("label", genre.get("label"));
            node.set("shelf", genre.get("shelf"));
            node.set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }
}
