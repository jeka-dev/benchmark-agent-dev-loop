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
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Compares with the catalog file itself, so that adding a genre does not break the tests. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    private MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInFileOrder() throws Exception {
        var expected = json.createArrayNode();
        for (JsonNode genre : catalog()) {
            ObjectNode node = expected.addObject();
            node.set("code", genre.get("code"));
            node.set("label", genre.get("label"));
            node.set("shelf", genre.get("shelf"));
            node.set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
        }

        String body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(json.readTree(body)).isEqualTo(expected);
    }

    @Test
    void holdsTheRestrictionOfEachGenre() throws Exception {
        for (JsonNode genre : catalog()) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).isRestricted())
                    .isEqualTo(genre.path("restricted").booleanValue(false));
        }
    }

    private JsonNode catalog() throws Exception {
        return json.readTree(Files.readString(Path.of("catalog/genres.json")));
    }
}
