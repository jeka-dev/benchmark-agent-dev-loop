package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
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

/** Compares with the file, not with fixed values: adding a genre to it must not break the tests. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private static final JsonMapper JSON = new JsonMapper();

    private final JsonNode file = JSON.readTree(Files.readString(Path.of("catalog/genres.json")));

    @Autowired
    private MockMvc mvc;

    GenresTest() throws Exception {
    }

    @Test
    void listGenres_returnsTheGenresOfTheFileInOrder() throws Exception {
        ArrayNode expected = JSON.createArrayNode();
        for (JsonNode genre : file) {
            expected.addObject()
                    .put("code", genre.get("code").stringValue())
                    .put("label", genre.get("label").stringValue())
                    .put("shelf", genre.get("shelf").intValue())
                    .set("minAge", genre.has("minAge") ? genre.get("minAge") : JSON.nullNode());
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }

    @Test
    void enum_holdsWhetherTheGenreIsRestricted() {
        for (JsonNode genre : file) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).isRestricted())
                    .isEqualTo(genre.path("restricted").booleanValue(false));
        }
    }
}
