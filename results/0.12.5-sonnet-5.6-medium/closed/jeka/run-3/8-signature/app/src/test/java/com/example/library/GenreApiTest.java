package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
class GenreApiTest {

    @Autowired
    MockMvc mvc;

    /** The expected values come from the catalog, so that adding a genre does not require to change this test. */
    @Test
    void listsTheGenresOfTheCatalogInItsOrder() throws Exception {
        List<Map<String, Object>> catalog = JsonPath.read(
                Files.readString(Path.of("catalog/genres.json"), StandardCharsets.UTF_8), "$");
        List<GenreDto> expected = catalog.stream()
                .map(genre -> new GenreDto(
                        (String) genre.get("code"),
                        (String) genre.get("label"),
                        ((Number) genre.get("shelf")).intValue(),
                        (Integer) genre.get("minAge")))
                .toList();

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(JsonMapper.shared().writeValueAsString(expected), JsonCompareMode.STRICT));
    }
}
