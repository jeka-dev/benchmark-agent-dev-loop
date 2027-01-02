package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Compares with the file itself, so that adding a genre does not require changing the tests. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresApiTest {

    private static final JsonMapper JSON = new JsonMapper();

    @Autowired
    private MockMvc mvc;

    @Test
    void listsTheGenresOfTheFileInOrder() throws Exception {
        List<Map<String, Object>> expected = new ArrayList<>();
        for (JsonNode genre : catalog()) {
            Map<String, Object> values = new LinkedHashMap<>();
            values.put("code", genre.get("code").asString());
            values.put("label", genre.get("label").asString());
            values.put("shelf", genre.get("shelf").asInt());
            values.put("minAge", genre.has("minAge") ? genre.get("minAge").asInt() : null);
            expected.add(values);
        }

        byte[] body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(JSON.readValue(body, List.class)).isNotEmpty().isEqualTo(expected);
    }

    @Test
    void enumHoldsWhetherGenresAreRestricted() {
        for (JsonNode genre : catalog()) {
            boolean restricted = genre.has("restricted") && genre.get("restricted").asBoolean();
            assertThat(Genre.valueOf(genre.get("code").asString()).isRestricted()).isEqualTo(restricted);
        }
    }

    private static JsonNode catalog() {
        return JSON.readTree(Path.of("catalog/genres.json"));
    }
}
