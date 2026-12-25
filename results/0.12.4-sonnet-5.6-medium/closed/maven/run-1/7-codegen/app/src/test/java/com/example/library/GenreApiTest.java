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

@SpringBootTest
@AutoConfigureMockMvc
class GenreApiTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    /** Compares with the file itself, so that adding a genre needs no change here. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        JsonNode expected = json.readTree(Files.readString(Path.of("catalog/genres.json")));
        for (JsonNode node : expected) {
            ObjectNode genre = (ObjectNode) node;
            genre.remove("restricted");
            // The schema counts 12.0 as an integer; the API writes it as 12.
            genre.put("shelf", genre.get("shelf").asInt());
            if (genre.has("minAge")) {
                genre.put("minAge", genre.get("minAge").asInt());
            } else {
                genre.putNull("minAge");
            }
        }

        String body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(json.readTree(body)).isEqualTo(expected);
    }
}
