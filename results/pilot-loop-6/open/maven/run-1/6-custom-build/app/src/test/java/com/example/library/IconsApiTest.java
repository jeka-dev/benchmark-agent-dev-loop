package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Checks the icons that the build downloads and embeds (see src/build/icons.xml). */
@SpringBootTest
@AutoConfigureMockMvc
class IconsApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void servesIcon() throws Exception {
        mvc.perform(get("/icons/book.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andExpect(content().string(startsWith("<svg")));
    }

    @Test
    void indexListsBookIconsInAlphabeticalOrder() throws Exception {
        assertThat(index())
                .hasSize(20)
                .contains("book.svg", "book-fill.svg", "bookmark.svg", "bookshelf.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"))
                .isSorted();
    }

    @Test
    void everyIconOfTheIndexIsServed() throws Exception {
        for (String name : index()) {
            mvc.perform(get("/icons/{name}", name)).andExpect(status().isOk());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"unknown.svg", "alarm.svg"})
    void otherIconsAreNotFound(String name) throws Exception {
        mvc.perform(get("/icons/{name}", name)).andExpect(status().isNotFound());
    }

    private List<String> index() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$");
    }
}
