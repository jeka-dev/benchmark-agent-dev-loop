package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:genres")
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    MockMvc mvc;

    // Compares with the file itself, so that adding a genre needs no change here.
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        JsonMapper json = new JsonMapper();
        ArrayNode expected = json.createArrayNode();
        for (JsonNode genre : json.readTree(Files.readString(Path.of("catalog/genres.json")))) {
            expected.addObject()
                    .<tools.jackson.databind.node.ObjectNode>set("code", genre.get("code"))
                    .<tools.jackson.databind.node.ObjectNode>set("label", genre.get("label"))
                    .<tools.jackson.databind.node.ObjectNode>set("shelf", genre.get("shelf"))
                    .set("minAge", genre.has("minAge") ? genre.get("minAge") : json.nullNode());
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(json.writeValueAsString(expected), JsonCompareMode.STRICT));
    }
}
