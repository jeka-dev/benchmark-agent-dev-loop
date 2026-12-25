package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class GenreApiTest {

    @Autowired
    private MockMvc mvc;

    // The expectation comes from the catalog, so that adding a genre needs no change here.
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        List<Map<String, Object>> catalog = JsonPath.read(Files.readString(Path.of("catalog/genres.json")), "$");
        List<Map<String, Object>> expected = catalog.stream().map(genre -> {
            Map<String, Object> fields = new LinkedHashMap<>();
            for (String name : List.of("code", "label", "shelf", "minAge")) {
                // The schema accepts 2.0 as an integer, which the API returns as 2.
                Object value = genre.get(name);
                fields.put(name, value instanceof Number number ? (Object) number.intValue() : value);
            }
            return fields;
        }).toList();

        String body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Map<String, Object>> actual = JsonPath.read(body, "$");

        assertThat(actual).containsExactlyElementsOf(expected);
    }
}
