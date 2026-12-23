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
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Compares the generated enum with the catalog, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = new JsonMapper();
    private final JsonNode catalog = json.readTree(Path.of("catalog/genres.json"));

    @Autowired
    private MockMvc mvc;

    @Test
    void listsGenresInTheOrderOfTheCatalog() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : catalog) {
            ObjectNode item = expected.addObject();
            item.set("code", genre.get("code"));
            item.set("label", genre.get("label"));
            item.set("shelf", genre.get("shelf"));
            item.set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }

    @Test
    void enumHoldsWhetherGenreIsRestricted() {
        assertThat(Genre.values()).hasSize(catalog.size());
        for (JsonNode genre : catalog) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).isRestricted())
                    .isEqualTo(genre.path("restricted").booleanValue(false));
        }
    }
}
