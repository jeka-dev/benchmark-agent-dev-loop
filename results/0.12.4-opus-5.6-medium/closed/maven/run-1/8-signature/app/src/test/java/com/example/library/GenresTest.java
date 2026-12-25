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

@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JsonMapper json;

    /** Expectations come from the catalog itself, so that adding a genre requires no change here. */
    @Test
    void listsGenresOfCatalogInOrder() throws Exception {
        JsonNode catalog = json.readTree(Path.of("catalog/genres.json"));
        assertThat(catalog.size()).isPositive();
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : catalog) {
            expected.addObject()
                    .put("code", genre.get("code").stringValue())
                    .put("label", genre.get("label").stringValue())
                    .put("shelf", genre.get("shelf").asInt())
                    .set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }
}
