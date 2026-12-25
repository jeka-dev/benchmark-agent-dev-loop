package org.example.library;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Compares with the catalog rather than with a fixed list, so that adding a genre needs no other change. */
@SpringBootTest
@AutoConfigureMockMvc
class GenreTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : json.readTree(Path.of("catalog/genres.json").toFile())) {
            expected.addObject()
                    .put("code", genre.get("code").stringValue())
                    .put("label", genre.get("label").stringValue())
                    .put("shelf", genre.get("shelf").intValue())
                    .put("minAge", genre.has("minAge") ? Integer.valueOf(genre.get("minAge").intValue()) : null);
        }

        String body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(json.readTree(body)).isEqualTo(expected);
    }
}
