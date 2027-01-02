package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:icons")
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    MockMvc mvc;

    @Test
    void servesTheSortedIndexAndEveryIconInIt() throws Exception {
        String index = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> names = JsonPath.read(index, "$");

        assertThat(names)
                .contains("book.svg", "bookmark.svg", "bookshelf.svg")
                .isSorted()
                .doesNotHaveDuplicates()
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"));
        for (String name : names) {
            String svg = mvc.perform(get("/icons/{name}", name))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType("image/svg+xml"))
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(svg).startsWith("<svg");
        }
    }

    @Test
    void otherIconsAreNotEmbedded() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }
}
