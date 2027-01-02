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
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Compares with the catalog itself, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenreApiTest {

    private final JsonMapper json = JsonMapper.builder().build();
    private final JsonNode catalog = json.readTree(new File("catalog/genres.json"));

    @Autowired
    MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        var expected = json.createArrayNode();
        for (JsonNode genre : catalog) {
            var item = expected.addObject();
            item.set("code", genre.get("code"));
            item.set("label", genre.get("label"));
            item.set("shelf", genre.get("shelf"));
            item.set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }

    @Test
    void enumHoldsWhetherEachGenreIsRestricted() {
        for (JsonNode genre : catalog) {
            assertThat(Genre.valueOf(genre.get("code").asString()).restricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }
}
