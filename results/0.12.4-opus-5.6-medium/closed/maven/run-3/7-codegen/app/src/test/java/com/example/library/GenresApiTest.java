package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/** Compares the API with the catalog itself, so that adding a genre does not require changing the tests. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresApiTest {

    private static final Path CATALOG = Path.of("catalog", "genres.json");

    @Autowired
    MockMvc mvc;
    @Autowired
    JsonMapper json;

    @Test
    void listsGenresOfTheCatalogInOrder() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : json.readTree(CATALOG)) {
            var node = expected.addObject();
            node.set("code", genre.get("code"));
            node.set("label", genre.get("label"));
            node.put("shelf", integer(genre, "shelf"));
            node.put("minAge", integer(genre, "minAge"));
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(expected).isNotEmpty();
        assertThat(json.readTree(body)).isEqualTo(expected);
    }

    @Test
    void enumHoldsWhetherGenreIsRestricted() {
        for (JsonNode genre : json.readTree(CATALOG)) {
            assertThat(Genre.valueOf(genre.get("code").asString()).isRestricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }

    /** The schema also accepts integers written like 12.0, which the API returns as 12. */
    private static Integer integer(JsonNode genre, String name) {
        return genre.has(name) ? genre.get(name).decimalValue().intValueExact() : null;
    }
}
