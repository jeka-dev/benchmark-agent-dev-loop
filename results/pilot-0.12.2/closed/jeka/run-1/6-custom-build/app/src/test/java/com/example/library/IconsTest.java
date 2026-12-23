package com.example.library;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The icons are embedded by the build: see jeka-src/Custom.java. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    /** The icons of Bootstrap Icons 1.11.3 whose name starts with 'book', sorted. */
    private static final List<String> ICONS = List.of(
            "book-fill.svg", "book-half.svg", "book.svg",
            "bookmark-check-fill.svg", "bookmark-check.svg", "bookmark-dash-fill.svg", "bookmark-dash.svg",
            "bookmark-fill.svg", "bookmark-heart-fill.svg", "bookmark-heart.svg", "bookmark-plus-fill.svg",
            "bookmark-plus.svg", "bookmark-star-fill.svg", "bookmark-star.svg", "bookmark-x-fill.svg",
            "bookmark-x.svg", "bookmark.svg", "bookmarks-fill.svg", "bookmarks.svg", "bookshelf.svg");

    /** Checksum of book.svg in the original archive. */
    private static final String BOOK_SVG_SHA_256 = "ae330ec1609b0a49ba94635e80eeffaf380e1a619affcc3881066407fadcdafb";

    @Autowired
    private MockMvc mvc;

    @Test
    void index_listsIconsInAlphabeticalOrder() throws Exception {
        mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", equalTo(ICONS)));
    }

    @Test
    void icon_isServedUnchanged() throws Exception {
        byte[] icon = mvc.perform(get("/icons/book.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml"))
                .andReturn().getResponse().getContentAsByteArray();

        byte[] checksum = MessageDigest.getInstance("SHA-256").digest(icon);
        assertThat(HexFormat.of().formatHex(checksum)).isEqualTo(BOOK_SVG_SHA_256);
    }

    @Test
    void allIndexedIcons_areServed() throws Exception {
        for (String icon : ICONS) {
            mvc.perform(get("/icons/{name}", icon)).andExpect(status().isOk());
        }
    }

    @Test
    void otherIcons_areNotEmbedded() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
        mvc.perform(get("/icons/journal-bookmark.svg")).andExpect(status().isNotFound());
    }

}
