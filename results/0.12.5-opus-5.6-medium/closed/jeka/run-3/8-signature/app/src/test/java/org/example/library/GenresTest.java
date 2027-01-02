package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Compares with the file the enum is generated from, so that adding a genre doesn't require to change this test. */
@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    private final List<Map<String, Object>> catalog = readCatalog();

    @Autowired
    MockMvc mvc;

    @Test
    void listsGenresInOrderOfFile() throws Exception {
        byte[] body = mvc.perform(get("/genres")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        List<Map<String, Object>> genres = JsonPath.read(new String(body, StandardCharsets.UTF_8), "$");

        List<Map<String, Object>> expected = new ArrayList<>();
        for (Map<String, Object> genre : catalog) {
            Map<String, Object> response = new HashMap<>();
            response.put("code", genre.get("code"));
            response.put("label", genre.get("label"));
            response.put("shelf", toInteger(genre.get("shelf")));
            response.put("minAge", toInteger(genre.get("minAge")));
            expected.add(response);
        }
        assertThat(genres).isNotEmpty().isEqualTo(expected);
    }

    @Test
    void enumTellsRestrictedGenres() {
        for (Map<String, Object> genre : catalog) {
            assertThat(Genre.valueOf((String) genre.get("code")).isRestricted())
                    .isEqualTo(genre.getOrDefault("restricted", false));
        }
    }

    /** For JSON Schema, 2.0 is an integer too. */
    private static Integer toInteger(Object number) {
        return number == null ? null : ((Number) number).intValue();
    }

    private static List<Map<String, Object>> readCatalog() {
        try {
            return JsonPath.read(Files.readString(Path.of("catalog/genres.json")), "$");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
