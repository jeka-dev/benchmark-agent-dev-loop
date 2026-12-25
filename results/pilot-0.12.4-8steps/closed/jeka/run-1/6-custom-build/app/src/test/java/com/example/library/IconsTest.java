package com.example.library;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The icons are embedded by the build: see jeka-src/Custom.java. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    MockMvc mvc;

    @Test
    void servesIcon() throws Exception {
        mvc.perform(get("/icons/book.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andExpect(content().string(startsWith("<svg")))
                .andExpect(content().string(containsString("class=\"bi bi-book\"")));
    }

    @Test
    void indexListsTheBookIconsSortedAndAllAreServed() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(json, "$");

        assertThat(names).hasSize(20).isSorted().doesNotHaveDuplicates()
                .contains("book.svg", "bookmark-star-fill.svg", "bookshelf.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"));
        for (String name : names) {
            mvc.perform(get("/icons/{name}", name)).andExpect(status().isOk());
        }
    }

    @Test
    void doesNotEmbedOtherIcons() throws Exception {
        // Both are in the downloaded archive
        mvc.perform(get("/icons/journal-bookmark.svg")).andExpect(status().isNotFound());
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }
}
