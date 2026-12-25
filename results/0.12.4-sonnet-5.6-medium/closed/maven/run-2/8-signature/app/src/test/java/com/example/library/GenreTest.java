package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class GenreTest {

    @Autowired
    MockMvc mvc;

    /** Compares with the catalog itself, so that adding a genre does not require changing the test. */
    @Test
    void listsTheGenresOfTheCatalogInItsOrder() throws Exception {
        List<Map<String, Object>> catalog = JsonPath.read(Files.readString(Path.of("catalog/genres.json")), "$");
        var expected = catalog.stream()
                .map(genre -> {
                    var shown = new LinkedHashMap<String, Object>();
                    for (String key : List.of("code", "label", "shelf", "minAge")) {
                        Object value = genre.get(key);
                        // JSON Schema counts 2.0 as an integer, and the API shows it as 2.
                        shown.put(key, value instanceof Number number ? number.intValue() : value);
                    }
                    return shown;
                })
                .toList();

        String body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        List<Map<String, Object>> actual = JsonPath.read(body, "$");
        assertThat(actual).containsExactlyElementsOf(expected);
    }
}
