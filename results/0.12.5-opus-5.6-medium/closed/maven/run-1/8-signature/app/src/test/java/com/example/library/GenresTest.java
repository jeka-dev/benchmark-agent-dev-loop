package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.genre.Genre;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Compares with catalog/genres.json itself, so that adding a genre does not require changing the tests. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = new JsonMapper();

    @Autowired
    private MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        JsonNode catalog = catalog();
        String body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode genres = json.readTree(body);

        assertThat(genres.size()).isEqualTo(catalog.size()).isPositive();
        for (int i = 0; i < catalog.size(); i++) {
            JsonNode expected = catalog.get(i);
            JsonNode actual = genres.get(i);
            assertThat(actual.propertyNames()).containsExactlyInAnyOrder("code", "label", "shelf", "minAge");
            assertThat(actual.get("code")).isEqualTo(expected.get("code"));
            assertThat(actual.get("label")).isEqualTo(expected.get("label"));
            assertThat(actual.get("shelf").intValue()).isEqualTo(expected.get("shelf").asInt());
            if (expected.has("minAge")) {
                assertThat(actual.get("minAge").intValue()).isEqualTo(expected.get("minAge").asInt());
            } else {
                assertThat(actual.get("minAge").isNull()).isTrue();
            }
        }
    }

    @Test
    void enumHoldsWhetherTheGenreIsRestricted() throws Exception {
        for (JsonNode genre : catalog()) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).isRestricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }

    private JsonNode catalog() throws Exception {
        return json.readTree(Files.readString(Path.of("catalog/genres.json")));
    }
}
