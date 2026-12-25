package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/** Compares with the content of the file, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = JsonMapper.shared();
    private final JsonNode file = json.readTree(readGenres());

    @Autowired
    private MockMvc mvc;

    @Test
    void listsTheGenresInTheOrderOfTheFile() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : file) {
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
    void enumTellsWhichGenresAreRestricted() {
        for (JsonNode genre : file) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).isRestricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }

    private static byte[] readGenres() {
        try {
            return Files.readAllBytes(Path.of("catalog/genres.json"));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
