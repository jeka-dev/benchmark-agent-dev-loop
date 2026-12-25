package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.genre.Genre;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/** Compares the application with the catalog itself, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private static final Path CATALOG = Path.of("catalog/genres.json");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper json;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : json.readTree(CATALOG.toFile())) {
            expected.addObject()
                    .put("code", genre.get("code").stringValue())
                    .put("label", genre.get("label").stringValue())
                    .put("shelf", genre.get("shelf").intValue())
                    .put("minAge", genre.has("minAge") ? genre.get("minAge").intValue() : null);
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(json.readTree(body)).isNotEmpty().isEqualTo(expected);
    }

    @Test
    void enumHoldsWhetherAGenreIsRestricted() {
        for (JsonNode genre : json.readTree(CATALOG.toFile())) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).isRestricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }
}
