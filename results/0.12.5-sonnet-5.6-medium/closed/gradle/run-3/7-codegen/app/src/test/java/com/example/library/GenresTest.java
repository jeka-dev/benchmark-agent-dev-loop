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

/** Compares with the catalog itself, so that adding a genre does not require changing this test. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:genres")
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        List<Map<String, Object>> catalog = JsonPath.read(Files.readString(Path.of("catalog/genres.json")), "$");
        List<Map<String, Object>> expected = catalog.stream().map(genre -> {
            Map<String, Object> fields = new LinkedHashMap<>();
            for (String name : List.of("code", "label", "shelf", "minAge")) {
                // minAge must be present, as null, when the catalog has none. A catalog may write 2 as 2.0.
                Object value = genre.get(name);
                fields.put(name, value instanceof Number number ? (Object) number.intValue() : value);
            }
            return fields;
        }).toList();

        String body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Map<String, Object>> actual = JsonPath.read(body, "$");

        assertThat(actual).isEqualTo(expected);
    }
}
