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

/** Compares the API with the catalog itself, so that adding a genre does not require changing this test. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    private MockMvc mvc;

    // The schema accepts 12.0 as an integer, which the API returns as 12.
    private static Integer toInt(Object number) {
        return number == null ? null : ((Number) number).intValue();
    }

    @Test
    void listsTheGenresOfTheCatalogInItsOrder() throws Exception {
        String catalog = Files.readString(Path.of("catalog/genres.json"));
        List<Map<String, Object>> genres = JsonPath.read(catalog, "$");
        List<Map<String, Object>> expected = genres.stream().map(genre -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("code", genre.get("code"));
            entry.put("label", genre.get("label"));
            entry.put("shelf", toInt(genre.get("shelf")));
            entry.put("minAge", toInt(genre.get("minAge")));
            return entry;
        }).toList();

        String body = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Map<String, Object>> actual = JsonPath.read(body, "$");

        // Map equality also checks that "minAge" is present when it is null, and that nothing else is exposed.
        assertThat(actual).containsExactlyElementsOf(expected);
    }
}
