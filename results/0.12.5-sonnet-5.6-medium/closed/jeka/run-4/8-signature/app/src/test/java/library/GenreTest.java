package library;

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
class GenreTest {

    @Autowired
    MockMvc mvc;

    // Compares with the catalog itself, so that adding a genre doesn't require changing the test
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        List<Map<String, Object>> catalog = JsonPath.read(Files.readString(Path.of("catalog/genres.json")), "$");
        List<Map<String, Object>> expected = new ArrayList<>();
        for (Map<String, Object> genre : catalog) {
            Map<String, Object> dto = new LinkedHashMap<>();
            for (String property : List.of("code", "label", "shelf", "minAge")) {
                dto.put(property, genre.get(property));
            }
            expected.add(dto);
        }

        String json = mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(JsonPath.<List<Map<String, Object>>>read(json, "$")).containsExactlyElementsOf(expected);
    }
}
