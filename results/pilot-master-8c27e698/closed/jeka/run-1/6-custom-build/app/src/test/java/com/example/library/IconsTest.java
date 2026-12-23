package com.example.library;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks the icons embedded by the 'generate-icons' task of the build (see jeka-src/Custom.java). */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    private static final List<String> ICONS = List.of(
            "book-fill.svg", "book-half.svg", "book.svg",
            "bookmark-check-fill.svg", "bookmark-check.svg", "bookmark-dash-fill.svg", "bookmark-dash.svg",
            "bookmark-fill.svg", "bookmark-heart-fill.svg", "bookmark-heart.svg", "bookmark-plus-fill.svg",
            "bookmark-plus.svg", "bookmark-star-fill.svg", "bookmark-star.svg", "bookmark-x-fill.svg",
            "bookmark-x.svg", "bookmark.svg", "bookmarks-fill.svg", "bookmarks.svg", "bookshelf.svg");

    @Autowired
    private MockMvc mvc;

    @Test
    void servesIconUnchanged() throws Exception {
        byte[] icon = mvc.perform(get("/icons/book.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml"))
                .andReturn().getResponse().getContentAsByteArray();

        // Checksum of this file in the Bootstrap Icons 1.11.3 archive
        assertEquals("ae330ec1609b0a49ba94635e80eeffaf380e1a619affcc3881066407fadcdafb",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(icon)));
    }

    @Test
    void servesSortedIndexOfIcons() throws Exception {
        String expected = ICONS.stream().map(name -> '"' + name + '"').collect(Collectors.joining(",", "[", "]"));

        mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json(expected, JsonCompareMode.STRICT));
    }

    @Test
    void servesAllIconsOfIndex() throws Exception {
        for (String icon : ICONS) {
            mvc.perform(get("/icons/" + icon)).andExpect(status().isOk());
        }
    }

    @Test
    void embedsOnlyBookIcons() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
        mvc.perform(get("/icons/journal-bookmark.svg")).andExpect(status().isNotFound());
    }

}
