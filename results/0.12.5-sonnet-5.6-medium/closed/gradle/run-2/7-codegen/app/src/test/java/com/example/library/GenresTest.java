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
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    MockMvc mvc;

    /** The expected answer comes from the catalog, so that adding a genre does not break the test. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        JsonNode expected = new JsonMapper().readTree(Path.of("catalog/genres.json").toFile());
        for (JsonNode node : expected) {
            var genre = (ObjectNode) node;
            genre.remove("restricted");
            if (!genre.has("minAge")) {
                genre.putNull("minAge");
            }
        }

        // STRICT also checks the order of arrays, and that there are no other properties.
        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }

    @Test
    void enumKeepsTheRestriction() {
        for (Genre genre : Genre.values()) {
            // The schema requires a minimum age for every restricted genre.
            if (genre.isRestricted()) {
                assertThat(genre.getMinAge()).as(genre.name()).isNotNull();
            }
        }
    }
}
