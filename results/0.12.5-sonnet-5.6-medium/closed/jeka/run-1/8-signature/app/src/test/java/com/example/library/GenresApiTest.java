package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest
@AutoConfigureMockMvc
class GenresApiTest {

    @Autowired
    MockMvc mvc;

    /** Compares with the catalog itself, so that adding a genre does not require to change this test. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        var expected = JsonMapper.shared().readTree(Path.of("catalog/genres.json"));
        for (var genre : expected) {
            ObjectNode node = (ObjectNode) genre;
            node.remove("restricted");
            if (!node.has("minAge")) {
                node.putNull("minAge");
            }
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }
}
