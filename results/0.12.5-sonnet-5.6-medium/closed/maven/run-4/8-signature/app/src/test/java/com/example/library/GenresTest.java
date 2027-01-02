package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    /** The expectation comes from the catalog, so that adding a genre needs no change here. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        List<JsonNode> expected = new ArrayList<>();
        for (JsonNode genre : json.readTree(Files.readString(Path.of("catalog/genres.json")))) {
            ObjectNode node = ((ObjectNode) genre.deepCopy());
            node.remove("restricted");
            if (!node.has("minAge")) {
                node.putNull("minAge");
            }
            expected.add(node);
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(json.writeValueAsString(expected), JsonCompareMode.STRICT));
    }

    @Test
    void enumHoldsTheRestriction() throws Exception {
        for (JsonNode genre : json.readTree(
                Files.readString(Path.of("catalog/genres.json"), StandardCharsets.UTF_8))) {
            assertThat(Genre.valueOf(genre.get("code").asString()).isRestricted())
                    .isEqualTo(genre.has("restricted") && genre.get("restricted").asBoolean());
        }
    }
}
