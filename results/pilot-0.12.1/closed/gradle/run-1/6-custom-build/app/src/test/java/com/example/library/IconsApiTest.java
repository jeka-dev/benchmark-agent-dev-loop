package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Checks the icons that the fetchIcons build task embeds. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void servesIcon() throws Exception {
        assertThat(fetch("book.svg", "image/svg+xml")).startsWith("<svg").contains("bi-book\"");
    }

    @Test
    void indexListsBookIconsAlphabeticallyAndEachIsServed() throws Exception {
        List<String> names = JsonPath.read(fetch("index.json", MediaType.APPLICATION_JSON_VALUE), "$");

        assertThat(names)
                .contains("book.svg", "book-fill.svg", "bookmark.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"))
                .doesNotHaveDuplicates()
                .isSorted();
        for (String name : names) {
            assertThat(fetch(name, "image/svg+xml")).as(name).startsWith("<svg");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"alarm.svg", "journal-bookmark.svg", "unknown.svg"})
    void otherIconsAreNotFound(String name) throws Exception {
        mvc.perform(get("/icons/{name}", name)).andExpect(status().isNotFound());
    }

    private String fetch(String name, String contentType) throws Exception {
        return mvc.perform(get("/icons/{name}", name))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(contentType))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
