package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest
@AutoConfigureMockMvc
class GenreApiTest {

    @Autowired
    MockMvc mvc;

    private final JsonMapper json = JsonMapper.builder().build();

    /** Compares with the catalog itself, so that adding a genre needs no change here. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        var expected = json.createArrayNode();
        var codes = new ArrayList<String>();
        for (JsonNode genre : json.readTree(new File("catalog/genres.json"))) {
            ObjectNode entry = expected.addObject();
            entry.set("code", genre.get("code"));
            entry.set("label", genre.get("label"));
            entry.set("shelf", genre.get("shelf"));
            entry.set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
            codes.add(genre.get("code").stringValue());
        }

        String body = mvc.perform(get("/genres").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(json.readTree(body)).hasSize(codes.size());
        assertThat(Genre.values()).extracting(Genre::name).containsExactlyElementsOf(codes);
    }
}
