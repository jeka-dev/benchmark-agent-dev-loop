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
class GenresTest {

    @Autowired
    MockMvc mvc;

    /** Compared with the file itself, so that adding a genre doesn't require to change this test. */
    @Test
    void servesTheGenresOfTheFileInOrder() throws Exception {
        List<Map<String, Object>> file = JsonPath.read(Files.readString(Path.of("catalog/genres.json")), "$");
        List<Map<String, Object>> expected = file.stream().map(genre -> {
            Map<String, Object> view = new LinkedHashMap<>();
            for (String key : List.of("code", "label", "shelf", "minAge")) {
                view.put(key, genre.get(key));
            }
            return view;
        }).toList();

        String json = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Map<String, Object>> served = JsonPath.read(json, "$");

        assertThat(served).isEqualTo(expected);
    }
}
