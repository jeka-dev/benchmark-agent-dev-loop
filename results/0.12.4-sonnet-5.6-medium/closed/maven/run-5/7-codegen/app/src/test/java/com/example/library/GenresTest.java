package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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
class GenresTest {

    @Autowired
    MockMvc mvc;

    /** Compares with the file itself, so that editing the genres needs no change here. */
    @Test
    void listsTheGenresOfTheCatalogInTheOrderOfTheFile() throws Exception {
        List<Map<String, Object>> catalog = JsonPath.read(
                Files.readString(Path.of("catalog/genres.json")), "$");
        List<Map<String, Object>> expected = new ArrayList<>();
        for (var genre : catalog) {
            var response = new LinkedHashMap<String, Object>();
            for (String field : List.of("code", "label", "shelf", "minAge")) {
                // The schema accepts 3.0 as an integer, which the API returns as 3.
                Object value = genre.get(field);
                response.put(field, value instanceof Number number ? (Object) number.intValue() : value);
            }
            expected.add(response);
        }

        String body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        List<Map<String, Object>> actual = JsonPath.read(body, "$");
        assertThat(actual).containsExactlyElementsOf(expected);
    }
}
