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
    MockMvc mvc;

    /** Compares with the file itself, so that the test still holds when genres are added. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        List<Map<String, Object>> catalog = JsonPath.read(Files.readString(Path.of("catalog/genres.json")), "$");
        var expected = catalog.stream().map(genre -> {
            var response = new LinkedHashMap<String, Object>();
            for (String key : List.of("code", "label", "shelf", "minAge")) {
                response.put(key, genre.get(key));
            }
            return response;
        }).toList();

        String json = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(JsonPath.<List<Map<String, Object>>>read(json, "$")).isEqualTo(expected);
    }
}
