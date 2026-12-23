package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Checks the icons that the build downloads and embeds. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void indexListsBookIconsInAlphabeticalOrder() throws Exception {
        assertThat(index())
                .hasSize(20)
                .contains("book.svg", "bookmark.svg", "bookshelf.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"))
                .isSorted();
    }

    @Test
    void servesEveryIconOfTheIndex() throws Exception {
        for (String name : index()) {
            String svg = mvc.perform(get("/icons/{name}", name))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType("image/svg+xml"))
                    .andReturn().getResponse().getContentAsString();
            assertThat(svg).as(name).startsWith("<svg").contains("bi-" + name.replace(".svg", ""));
        }
    }

    @Test
    void doesNotServeOtherIcons() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }

    private List<String> index() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$");
    }
}
