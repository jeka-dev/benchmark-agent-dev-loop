package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.File;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Compares with the catalog itself, so that adding a genre to it does not require changing the tests. */
@SpringBootTest
@AutoConfigureMockMvc
class GenreTests {

    private final JsonMapper json = new JsonMapper();
    private final JsonNode catalog = json.readTree(new File("catalog/genres.json"));

    @Autowired
    private MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsByteArray();
        JsonNode genres = json.readTree(body);

        assertThat(genres.size()).isEqualTo(catalog.size()).isPositive();
        for (int i = 0; i < catalog.size(); i++) {
            JsonNode expected = catalog.get(i);
            JsonNode actual = genres.get(i);
            assertThat(actual.propertyNames()).containsExactlyInAnyOrder("code", "label", "shelf", "minAge");
            assertThat(actual.get("code")).isEqualTo(expected.get("code"));
            assertThat(actual.get("label")).isEqualTo(expected.get("label"));
            assertThat(actual.get("shelf").asInt()).isEqualTo(expected.get("shelf").asInt());
            if (expected.has("minAge")) {
                assertThat(actual.get("minAge").asInt()).isEqualTo(expected.get("minAge").asInt());
            } else {
                assertThat(actual.get("minAge").isNull()).isTrue();
            }
        }
    }

    @Test
    void enumHoldsTheRestriction() {
        for (JsonNode genre : catalog) {
            boolean restricted = genre.has("restricted") && genre.get("restricted").asBoolean();
            assertThat(Genre.valueOf(genre.get("code").asString()).isRestricted()).isEqualTo(restricted);
        }
    }
}
