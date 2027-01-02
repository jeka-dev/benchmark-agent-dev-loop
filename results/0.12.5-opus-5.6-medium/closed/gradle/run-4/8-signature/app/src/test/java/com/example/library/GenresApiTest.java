package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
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
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest
@AutoConfigureMockMvc
class GenresApiTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired
    private MockMvc mvc;

    /** Compares with the file itself, so that adding a genre doesn't require changing this test. */
    @Test
    void listsGenresInTheOrderOfTheFile() throws Exception {
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : json.readTree(Files.readString(Path.of("catalog/genres.json")))) {
            ObjectNode item = expected.addObject();
            item.set("code", genre.get("code"));
            item.set("label", genre.get("label"));
            item.put("shelf", genre.get("shelf").intValue());
            item.put("minAge", genre.has("minAge") ? (Integer) genre.get("minAge").intValue() : null);
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(expected).isNotEmpty();
        assertThat(json.readTree(body)).isEqualTo(expected);
    }
}
