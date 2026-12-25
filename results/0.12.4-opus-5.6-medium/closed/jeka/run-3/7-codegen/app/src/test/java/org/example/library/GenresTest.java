package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/** Compares with the catalog itself, so that adding a genre to it doesn't require to change this test. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = new JsonMapper();
    private final JsonNode catalog = json.readTree(Path.of("catalog/genres.json"));

    @Autowired
    MockMvc mvc;

    @Test
    void listsGenresInOrderOfCatalog() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : catalog) {
            expected.addObject()
                    .put("code", genre.get("code").asString())
                    .put("label", genre.get("label").asString())
                    .put("shelf", genre.get("shelf").asInt())
                    .set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(expected).isNotEmpty();
        assertThat(json.readTree(body)).isEqualTo(expected);
    }

    @Test
    void enumHoldsRestriction() {
        for (JsonNode genre : catalog) {
            boolean restricted = genre.has("restricted") && genre.get("restricted").asBoolean();
            assertThat(Genre.valueOf(genre.get("code").asString()).isRestricted()).isEqualTo(restricted);
        }
    }
}
