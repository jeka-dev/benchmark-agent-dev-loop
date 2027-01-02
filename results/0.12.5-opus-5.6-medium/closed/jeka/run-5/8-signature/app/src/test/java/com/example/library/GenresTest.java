package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Compares with the content of catalog/genres.json, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = JsonMapper.shared();
    private final JsonNode catalog = json.readTree(Path.of("catalog/genres.json").toFile());

    @Autowired
    MockMvcTester mvc;

    @Test
    void listsGenresInOrderOfCatalog() throws Exception {
        MvcTestResult result = mvc.get().uri("/genres").exchange();
        assertThat(result).hasStatusOk().hasContentType("application/json");

        JsonNode genres = json.readTree(result.getResponse().getContentAsByteArray());
        assertThat(genres.size()).isEqualTo(catalog.size()).isPositive();
        for (int i = 0; i < catalog.size(); i++) {
            JsonNode actual = genres.get(i);
            JsonNode expected = catalog.get(i);
            assertThat(actual.propertyNames()).containsExactly("code", "label", "shelf", "minAge");
            assertThat(actual.get("code")).isEqualTo(expected.get("code"));
            assertThat(actual.get("label")).isEqualTo(expected.get("label"));
            assertThat(actual.get("shelf").intValue()).isEqualTo(expected.get("shelf").intValue());
            if (expected.has("minAge")) {
                assertThat(actual.get("minAge").intValue()).isEqualTo(expected.get("minAge").intValue());
            } else {
                assertThat(actual.get("minAge").isNull()).isTrue();
            }
        }
    }

    @Test
    void enumHoldsWhetherGenreIsRestricted() {
        for (JsonNode genre : catalog) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).isRestricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }
}
