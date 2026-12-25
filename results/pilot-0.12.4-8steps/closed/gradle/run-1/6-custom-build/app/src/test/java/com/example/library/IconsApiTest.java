package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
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
                .andExpect(content().string(containsString("class=\"bi bi-book\"")));
    }

    @Test
    void indexListsBookIconsAlphabetically() throws Exception {
        List<String> names = index();

        assertThat(names)
                .contains("book.svg", "book-half.svg", "bookmark.svg", "bookshelf.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"))
                .doesNotHaveDuplicates()
                .isSorted();
    }

    @Test
    void servesEveryIconOfTheIndex() throws Exception {
        for (String name : index()) {
            mvc.perform(get("/icons/{name}", name))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("<svg")));
        }
    }

    @Test
    void otherIconsAreNotFound() throws Exception {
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
