package com.example.library;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks the icons embedded by the build (see jeka-src/IconsKBean.java). */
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
                .andExpect(content().string(startsWith("<svg ")));
    }

    @Test
    void indexListsAllIconsInAlphabeticalOrder() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();

        List<String> names = JsonPath.read(json, "$");
        assertEquals(20, names.size());
        assertEquals(names.stream().sorted().toList(), names);
        for (String name : names) {
            assertTrue(name.startsWith("book") && name.endsWith(".svg"), name);
            mvc.perform(get("/icons/{name}", name)).andExpect(status().isOk());
        }
    }

    @Test
    void otherIconsAreNotEmbedded() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }

}
