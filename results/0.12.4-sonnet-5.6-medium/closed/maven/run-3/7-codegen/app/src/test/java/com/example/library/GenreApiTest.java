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
class GenreApiTest {

    @Autowired
    MockMvc mvc;

    /** Compares with the catalog itself, so that adding a genre needs no change here. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        List<Map<String, Object>> catalog = JsonPath.read(
                Files.readString(Path.of("catalog/genres.json")), "$");
        List<Map<String, Object>> expected = new ArrayList<>();
        for (Map<String, Object> genre : catalog) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", genre.get("code"));
            item.put("label", genre.get("label"));
            item.put("shelf", ((Number) genre.get("shelf")).intValue());
            Number minAge = (Number) genre.get("minAge");
            item.put("minAge", minAge == null ? null : minAge.intValue());
            expected.add(item);
        }

        String json = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Map<String, Object>> actual = JsonPath.read(json, "$");

        // Map equality also checks that there is no other field, and that a null minAge is present.
        assertThat(actual).containsExactlyElementsOf(expected);
    }
}
