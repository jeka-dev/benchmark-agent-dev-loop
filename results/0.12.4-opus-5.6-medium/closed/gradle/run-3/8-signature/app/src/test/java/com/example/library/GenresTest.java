package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/** Compares with the catalog file rather than fixed values, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = new JsonMapper();
    private final JsonNode catalog = json.readTree(Path.of("catalog/genres.json").toFile());

    @Autowired
    private MockMvc mvc;

    @Test
    void listsGenresInCatalogOrder() throws Exception {
        String body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode genres = json.readTree(body);

        assertThat(genres.size()).isEqualTo(catalog.size()).isPositive();
        for (int i = 0; i < catalog.size(); i++) {
            JsonNode actual = genres.get(i);
            JsonNode expected = catalog.get(i);
            assertThat(actual.propertyNames()).containsExactlyInAnyOrder("code", "label", "shelf", "minAge");
            assertThat(actual.get("code").asString()).isEqualTo(expected.get("code").asString());
            assertThat(actual.get("label").asString()).isEqualTo(expected.get("label").asString());
            assertThat(actual.get("shelf").asInt()).isEqualTo(expected.get("shelf").asInt());
            assertThat(actual.get("minAge").isNull()).isEqualTo(!expected.has("minAge"));
            assertThat(actual.get("minAge").asInt(0)).isEqualTo(expected.path("minAge").asInt(0));
        }
    }

    @Test
    void enumHoldsRestriction() {
        for (JsonNode genre : catalog) {
            assertThat(Genre.valueOf(genre.get("code").asString()).isRestricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }
}
