package com.example.library;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The icons are embedded by the build: see jeka-src/Custom.java. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void icon_isServedAsSvg() throws Exception {
        mvc.perform(get("/icons/book.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andExpect(content().string(startsWith("<svg")));
    }

    @Test
    void index_listsServedIconsSorted() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        List<String> names = List.of(jsonMapper.readValue(json, String[].class));

        assertTrue(names.containsAll(List.of("book.svg", "book-half.svg", "bookmark.svg", "bookshelf.svg")), json);
        assertEquals(names.stream().sorted().toList(), names);
        for (String name : names) {
            assertTrue(name.startsWith("book") && name.endsWith(".svg"), name);
            mvc.perform(get("/icons/{name}", name)).andExpect(status().isOk());
        }
    }

    @Test
    void otherIcons_areNotEmbedded() throws Exception {
        mvc.perform(get("/icons/journal-bookmark.svg")).andExpect(status().isNotFound());
    }
}
