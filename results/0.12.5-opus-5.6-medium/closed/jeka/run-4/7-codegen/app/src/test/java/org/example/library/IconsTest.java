package org.example.library;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** The icons are embedded by the build: see jeka-src/Custom.java. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void servesSortedIndex() throws Exception {
        mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        ["book-fill.svg", "book-half.svg", "book.svg",
                         "bookmark-check-fill.svg", "bookmark-check.svg",
                         "bookmark-dash-fill.svg", "bookmark-dash.svg",
                         "bookmark-fill.svg",
                         "bookmark-heart-fill.svg", "bookmark-heart.svg",
                         "bookmark-plus-fill.svg", "bookmark-plus.svg",
                         "bookmark-star-fill.svg", "bookmark-star.svg",
                         "bookmark-x-fill.svg", "bookmark-x.svg",
                         "bookmark.svg",
                         "bookmarks-fill.svg", "bookmarks.svg",
                         "bookshelf.svg"]""", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"book.svg", "bookmark-x.svg", "bookshelf.svg"})
    void servesIcons(String name) throws Exception {
        mvc.perform(get("/icons/" + name))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andExpect(content().string(startsWith("<svg")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"alarm.svg", "journal-bookmark.svg"})
    void embedsOnlyBookIcons(String name) throws Exception {
        mvc.perform(get("/icons/" + name)).andExpect(status().isNotFound());
    }
}
