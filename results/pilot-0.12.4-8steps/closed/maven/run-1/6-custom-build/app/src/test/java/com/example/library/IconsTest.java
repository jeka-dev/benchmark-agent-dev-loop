package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** The icons are fetched by the build: see the fetch-icons execution in pom.xml. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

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
    void indexListsExactlyTheEmbeddedIconsInOrder() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        List<String> index = JsonPath.read(json, "$");

        Resource[] embedded = new PathMatchingResourcePatternResolver().getResources("classpath:/static/icons/*");
        List<String> icons = Stream.of(embedded)
                .map(Resource::getFilename)
                .filter(name -> !name.equals("index.json"))
                .sorted()
                .toList();

        assertThat(index).isEqualTo(icons)
                .contains("book.svg", "book-fill.svg", "bookmark.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"));
    }

    @Test
    void doesNotEmbedOtherIcons() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }
}
