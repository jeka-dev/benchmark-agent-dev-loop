package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Checks the icons which the fetchIcons Gradle task adds to the application. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    MockMvc mvc;

    @Test
    void servesAnIcon() throws Exception {
        String svg = mvc.perform(get("/icons/book.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andReturn().getResponse().getContentAsString();

        assertThat(svg).startsWith("<svg").contains("bi-book");
    }

    @Test
    void indexListsTheBookIconsInOrderAndEachOneIsServed() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/json"))
                .andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(json, "$");

        assertThat(names)
                .contains("book.svg", "book-fill.svg", "bookmark.svg", "bookshelf.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"))
                .doesNotHaveDuplicates()
                .isSorted();
        for (String name : names) {
            mvc.perform(get("/icons/{name}", name)).andExpect(status().isOk());
        }
    }

    @Test
    void otherIconsAreNotFound() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
        mvc.perform(get("/icons/journal-bookmark.svg")).andExpect(status().isNotFound());
    }
}
