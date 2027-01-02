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

/** Compares with the catalog itself, so that adding a genre there requires no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = JsonMapper.shared();
    private final JsonNode catalog = json.readTree(Path.of("catalog/genres.json"));

    @Autowired
    private MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : catalog) {
            expected.addObject()
                    .put("code", genre.get("code").stringValue())
                    .put("label", genre.get("label").stringValue())
                    .put("shelf", genre.get("shelf").intValue())
                    .put("minAge", genre.has("minAge") ? (Integer) genre.get("minAge").intValue() : null);
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(json.readTree(body)).isEqualTo(expected);
    }

    @Test
    void enumHoldsWhetherGenresAreRestricted() {
        for (JsonNode genre : catalog) {
            boolean restricted = genre.has("restricted") && genre.get("restricted").booleanValue();
            assertThat(Genre.valueOf(genre.get("code").stringValue()).isRestricted()).isEqualTo(restricted);
        }
    }
}
