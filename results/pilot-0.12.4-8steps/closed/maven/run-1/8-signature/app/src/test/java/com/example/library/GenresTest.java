package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.genre.Genre;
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
import tools.jackson.databind.node.ObjectNode;

/** Expectations come from genres.json itself, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private static final JsonMapper JSON = new JsonMapper();

    private final JsonNode catalog = JSON.readTree(Path.of("catalog", "genres.json"));

    @Autowired
    private MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        ArrayNode expected = JSON.createArrayNode();
        for (JsonNode genre : catalog) {
            ObjectNode item = expected.addObject();
            item.set("code", genre.get("code"));
            item.set("label", genre.get("label"));
            item.put("shelf", genre.get("shelf").asInt()); // 12.0 is a valid integer too
            item.set("minAge", genre.has("minAge") ? JSON.valueToTree(genre.get("minAge").asInt()) : JSON.nullNode());
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(JSON.readTree(body)).isNotEmpty().isEqualTo(expected);
    }

    @Test
    void enumHoldsWhetherTheGenreIsRestricted() {
        for (JsonNode genre : catalog) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).isRestricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }
}
