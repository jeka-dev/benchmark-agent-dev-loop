package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.File;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = JsonMapper.builder().build();

    private final JsonNode catalog = json.readTree(new File("catalog/genres.json"));

    @Autowired
    private MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        String body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode genres = json.readTree(body);

        assertThat(genres.size()).isEqualTo(catalog.size());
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
    void enumHoldsWhetherAGenreIsRestricted() {
        for (JsonNode expected : catalog) {
            Genre genre = Genre.valueOf(expected.get("code").asString());

            assertThat(genre.isRestricted())
                    .isEqualTo(expected.has("restricted") && expected.get("restricted").asBoolean());
        }
    }
}
