package com.example.library;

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

@SpringBootTest
@AutoConfigureMockMvc
class GenresApiTest {

    private static final JsonMapper JSON = JsonMapper.shared();

    @Autowired
    private MockMvc mvc;

    /** Compares with the catalog itself, so that adding a genre to it does not require changing this test. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        ArrayNode expected = JSON.createArrayNode();
        for (JsonNode genre : JSON.readTree(Path.of("catalog/genres.json").toFile())) {
            expected.addObject()
                    .put("code", genre.get("code").asString())
                    .put("label", genre.get("label").asString())
                    .put("shelf", genre.get("shelf").asInt())
                    .set("minAge", genre.has("minAge") ? genre.get("minAge") : JSON.nullNode());
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(expected).isNotEmpty();
        assertThat(JSON.readTree(body)).isEqualTo(expected);
    }
}
