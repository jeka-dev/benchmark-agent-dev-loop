package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Compares with the catalog itself, so that adding a genre needs no change here. */
@SpringBootTest
@AutoConfigureMockMvc
class GenreApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        List<Map<String, Object>> catalog = JsonPath.read(new File("catalog/genres.json"), "$");
        var expected = catalog.stream().map(genre -> {
            var dto = new LinkedHashMap<String, Object>();
            dto.put("code", genre.get("code"));
            dto.put("label", genre.get("label"));
            dto.put("shelf", asInteger(genre.get("shelf")));
            dto.put("minAge", asInteger(genre.get("minAge")));
            return dto;
        }).toList();

        var json = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        List<Map<String, Object>> actual = JsonPath.read(json, "$");

        // Map equality also checks that "minAge" is present when null, and that nothing else is exposed.
        assertThat(actual).isEqualTo(expected);
    }

    /** The schema also accepts an integer written as 3.0, which the API returns as 3. */
    private static Integer asInteger(Object number) {
        return number == null ? null : ((Number) number).intValue();
    }
}
