package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import org.example.library.genre.Genre;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/** Compares with the catalog itself, so that adding a genre to it does not require to change this test. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private static final JsonMapper JSON = JsonMapper.shared();

    private final JsonNode catalog = JSON.readTree(Path.of("catalog/genres.json"));

    @Autowired
    MockMvc mvc;

    @Test
    void listsGenresInCatalogOrder() throws Exception {
        ArrayNode expected = JSON.createArrayNode();
        for (JsonNode genre : catalog) {
            expected.addObject()
                    .put("code", genre.get("code").stringValue())
                    .put("label", genre.get("label").stringValue())
                    .put("shelf", genre.get("shelf").asInt())
                    .put("minAge", genre.has("minAge") ? (Integer) genre.get("minAge").asInt() : null);
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(JSON.readTree(body)).isEqualTo(expected);
    }

    @Test
    void enumHoldsRestriction() {
        for (JsonNode genre : catalog) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).isRestricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }
}
