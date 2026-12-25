package org.example.library;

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

/** Compares with the catalog itself, so that adding a genre requires no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final JsonMapper mapper = new JsonMapper();

    @Autowired
    MockMvc mvc;

    @Test
    void listsGenresOfTheCatalogInOrder() throws Exception {
        ArrayNode expected = mapper.createArrayNode();
        for (JsonNode genre : mapper.readTree(Path.of("catalog/genres.json").toFile())) {
            expected.addObject()
                    .put("code", genre.get("code").stringValue())
                    .put("label", genre.get("label").stringValue())
                    .put("shelf", genre.get("shelf").intValue())
                    .set("minAge", genre.has("minAge") ? genre.get("minAge") : mapper.nullNode());
        }

        String json = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(expected).isNotEmpty();
        assertThat(mapper.readTree(json)).isEqualTo(expected);
    }

    @Test
    void enumHoldsOtherValues() throws Exception {
        for (JsonNode genre : mapper.readTree(Path.of("catalog/genres.json").toFile())) {
            assertThat(Genre.valueOf(genre.get("code").stringValue()).isRestricted())
                    .isEqualTo(genre.path("restricted").asBoolean(false));
        }
    }
}
