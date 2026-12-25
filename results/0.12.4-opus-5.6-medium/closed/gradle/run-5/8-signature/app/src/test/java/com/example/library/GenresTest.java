package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Compares the application with the catalog itself, so that adding a genre does not require changing the tests. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        List<JsonNode> expected = new ArrayList<>();
        for (JsonNode genre : catalog()) {
            ObjectNode node = JSON.createObjectNode();
            node.set("code", genre.get("code"));
            node.set("label", genre.get("label"));
            node.put("shelf", integer(genre.get("shelf")));
            node.put("minAge", genre.has("minAge") ? integer(genre.get("minAge")) : null);
            expected.add(node);
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(expected).isNotEmpty();
        assertThat(JSON.readTree(body)).containsExactlyElementsOf(expected);
    }

    @Test
    void enumHoldsWhetherTheGenreIsRestricted() {
        for (JsonNode genre : catalog()) {
            boolean restricted = genre.has("restricted") && genre.get("restricted").booleanValue();
            assertThat(Genre.valueOf(genre.get("code").asString()).isRestricted()).isEqualTo(restricted);
        }
    }

    /** JSON Schema also accepts 12.0 as an integer. */
    private static Integer integer(JsonNode number) {
        return number.decimalValue().intValueExact();
    }

    private static JsonNode catalog() {
        return JSON.readTree(Path.of("catalog/genres.json"));
    }
}
