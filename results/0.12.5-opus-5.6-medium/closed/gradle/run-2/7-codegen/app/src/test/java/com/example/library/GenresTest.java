package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.genre.Genre;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

/** Compares with genres.json rather than with fixed values, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = new JsonMapper();
    private final JsonNode file = json.readTree(Path.of("catalog", "genres.json").toFile());

    @Autowired
    private MockMvc mvc;

    @Test
    void listsGenresInTheOrderOfTheFile() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : file) {
            expected.addObject()
                    .put("code", genre.get("code").asString())
                    .put("label", genre.get("label").asString())
                    .put("shelf", genre.get("shelf").asInt())
                    .put("minAge", genre.has("minAge") ? genre.get("minAge").asInt() : null);
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(json.readTree(new String(body, StandardCharsets.UTF_8))).isEqualTo(expected);
    }

    @Test
    void enumHoldsWhetherGenresAreRestricted() {
        assertThat(Genre.values()).hasSize(file.size());
        for (JsonNode genre : file) {
            assertThat(Genre.valueOf(genre.get("code").asString()).isRestricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }
}
