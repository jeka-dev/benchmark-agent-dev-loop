package com.example.library;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The icons are embedded by the build: see jeka-src/Custom.java. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    private static final List<String> NAMES = List.of(
            "book-fill.svg",
            "book-half.svg",
            "book.svg",
            "bookmark-check-fill.svg",
            "bookmark-check.svg",
            "bookmark-dash-fill.svg",
            "bookmark-dash.svg",
            "bookmark-fill.svg",
            "bookmark-heart-fill.svg",
            "bookmark-heart.svg",
            "bookmark-plus-fill.svg",
            "bookmark-plus.svg",
            "bookmark-star-fill.svg",
            "bookmark-star.svg",
            "bookmark-x-fill.svg",
            "bookmark-x.svg",
            "bookmark.svg",
            "bookmarks-fill.svg",
            "bookmarks.svg",
            "bookshelf.svg"
    );

    private static final String BOOK_SVG_SHA256 = "ae330ec1609b0a49ba94635e80eeffaf380e1a619affcc3881066407fadcdafb";

    @Autowired
    private MockMvc mvc;

    @Test
    void servesIndexOfAllIcons() throws Exception {
        byte[] index = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsByteArray();

        assertEquals(NAMES, List.of(new ObjectMapper().readValue(index, String[].class)));
        for (String name : NAMES) {
            mvc.perform(get("/icons/" + name))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType("image/svg+xml"));
        }
    }

    @Test
    void servesIconUnchanged() throws Exception {
        byte[] icon = mvc.perform(get("/icons/book.svg")).andReturn().getResponse().getContentAsByteArray();

        byte[] digest = MessageDigest.getInstance("SHA-256").digest(icon);
        assertEquals(BOOK_SVG_SHA256, HexFormat.of().formatHex(digest));
    }

    @Test
    void doesNotServeOtherIcons() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }
}
