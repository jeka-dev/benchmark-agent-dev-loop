package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.File;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** Compares with the catalog itself, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenreTest {

    private final ObjectMapper json = new ObjectMapper();

    @Autowired
    MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        var expected = json.createArrayNode();
        for (JsonNode genre : catalog()) {
            ObjectNode item = expected.addObject();
            item.set("code", genre.get("code"));
            item.put("label", genre.get("label").textValue());
            item.put("shelf", genre.get("shelf").intValue());
            item.set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
        }

        // STRICT checks the order and that there are no other fields.
        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }

    @Test
    void enumHoldsTheValuesOfTheCatalog() throws Exception {
        JsonNode catalog = catalog();
        assertThat(Genre.values()).hasSize(catalog.size());
        for (JsonNode genre : catalog) {
            Genre constant = Genre.valueOf(genre.get("code").textValue());
            assertThat(constant.label()).isEqualTo(genre.get("label").textValue());
            assertThat(constant.shelf()).isEqualTo(genre.get("shelf").intValue());
            assertThat(constant.restricted()).isEqualTo(genre.path("restricted").booleanValue());
            assertThat(constant.minAge())
                    .isEqualTo(genre.has("minAge") ? genre.get("minAge").intValue() : null);
        }
    }

    private JsonNode catalog() throws Exception {
        return json.readTree(new File("catalog/genres.json"));
    }
}
