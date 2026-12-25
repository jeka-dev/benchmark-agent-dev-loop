package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Compares with catalog/genres.json, so that adding a genre there doesn't require to change the test. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = JsonMapper.shared();
    private final JsonNode catalog = json.readTree(Path.of("catalog/genres.json").toFile());

    @Autowired
    MockMvc mvc;

    @Test
    void listsGenresInTheOrderOfTheFile() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : catalog) {
            ObjectNode node = expected.addObject();
            node.set("code", genre.get("code"));
            node.set("label", genre.get("label"));
            node.set("shelf", genre.get("shelf"));
            node.set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
        }

        String body = mvc.perform(get("/genres")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(json.readTree(body)).isEqualTo(expected);
    }

    @Test
    void enumHoldsTheRestrictedFlag() {
        for (JsonNode genre : catalog) {
            assertThat(Genre.valueOf(genre.get("code").asString()).isRestricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }
}
