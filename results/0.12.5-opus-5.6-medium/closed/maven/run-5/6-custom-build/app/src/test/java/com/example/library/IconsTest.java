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

/** The icons and their index are produced by the fetch-icons execution in pom.xml. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void indexListsTheBookIconsSorted() throws Exception {
        List<String> names = index();

        assertThat(names)
                .contains("book.svg", "book-fill.svg", "bookmark.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"))
                .isSorted()
                .doesNotHaveDuplicates();
    }

    @Test
    void servesEveryIconOfTheIndex() throws Exception {
        for (String name : index()) {
            String svg = mvc.perform(get("/icons/" + name))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType("image/svg+xml"))
                    .andReturn().getResponse().getContentAsString();
            assertThat(svg).as(name).startsWith("<svg");
        }
    }

    @Test
    void otherIconsAreNotEmbedded() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }

    private List<String> index() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$");
    }
}
