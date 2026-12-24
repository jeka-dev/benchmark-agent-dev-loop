package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/** Compares with the catalog itself, so that editing it does not require editing this test. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        JsonNode catalog = json.readTree(Files.readAllBytes(Path.of("catalog/genres.json")));
        var expected = json.createArrayNode();
        for (JsonNode genre : catalog) {
            ObjectNode item = expected.addObject();
            item.set("code", genre.get("code"));
            item.set("label", genre.get("label"));
            // By value: the schema also accepts an integer written as 12.0.
            item.put("shelf", genre.get("shelf").intValue());
            if (genre.has("minAge")) {
                item.put("minAge", genre.get("minAge").intValue());
            } else {
                item.putNull("minAge");
            }
        }

        String response = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(json.readTree(response)).isEqualTo(expected);
    }

    @Test
    void enumKeepsWhetherAGenreIsRestricted() throws Exception {
        for (JsonNode genre : json.readTree(Files.readAllBytes(Path.of("catalog/genres.json")))) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).restricted())
                    .isEqualTo(genre.has("restricted") && genre.get("restricted").booleanValue());
        }
    }
}
