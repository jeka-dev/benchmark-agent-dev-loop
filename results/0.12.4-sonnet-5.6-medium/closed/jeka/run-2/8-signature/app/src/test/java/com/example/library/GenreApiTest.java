package com.example.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class GenreApiTest {

    @Autowired
    MockMvc mvc;

    // Compares with the file, so that adding a genre does not break the test
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        List<Map<String, Object>> catalog = JsonPath.read(Files.readString(Path.of("catalog/genres.json")), "$");
        String json = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        List<Map<String, Object>> genres = JsonPath.read(json, "$");

        assertEquals(catalog.size(), genres.size());
        for (int i = 0; i < catalog.size(); i++) {
            Map<String, Object> expected = catalog.get(i);
            Map<String, Object> actual = genres.get(i);
            assertEquals(java.util.Set.of("code", "label", "shelf", "minAge"), actual.keySet());
            for (String property : actual.keySet()) {
                assertEquals(comparable(expected.get(property)), comparable(actual.get(property)), property);
            }
        }
    }

    @Test
    void enumKeepsTheRestriction() throws IOException {
        List<String> restricted = JsonPath.read(Files.readString(Path.of("catalog/genres.json")),
                "$[?(@.restricted == true)].code");

        assertEquals(restricted, java.util.Arrays.stream(Genre.values())
                .filter(Genre::isRestricted).map(Genre::name).toList());
    }

    // In JSON, 2 and 2.0 are the same integer
    private static Object comparable(Object value) {
        return value instanceof Number number ? number.intValue() : value;
    }
}
