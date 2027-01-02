package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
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
class GenresTest {

    @Autowired
    MockMvc mvc;

    /** Compares with the file rather than with a fixed list, so that adding a genre doesn't break the test. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        List<Map<String, Object>> catalog = JsonPath.read(Files.readString(Path.of("catalog/genres.json")), "$");

        String response = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<Map<String, Object>> genres = JsonPath.read(response, "$");

        assertThat(genres).hasSameSizeAs(catalog);
        for (int i = 0; i < catalog.size(); i++) {
            var expected = catalog.get(i);
            assertThat(genres.get(i))
                    .containsOnlyKeys("code", "label", "shelf", "minAge")
                    .containsEntry("code", expected.get("code"))
                    .containsEntry("label", expected.get("label"))
                    .containsEntry("shelf", expected.get("shelf"))
                    .containsEntry("minAge", expected.get("minAge"));
        }
    }
}
