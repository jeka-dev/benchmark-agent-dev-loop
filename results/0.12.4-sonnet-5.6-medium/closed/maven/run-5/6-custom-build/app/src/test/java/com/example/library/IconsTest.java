package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.InputStream;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Compares what the application serves with the archive downloaded by the build. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    MockMvc mvc;

    @Test
    void servesExactlyTheBookIconsOfTheArchiveUnchanged() throws Exception {
        String index = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(index, "$");

        try (ZipFile zip = new ZipFile("target/bootstrap-icons.zip")) {
            var entries = zip.stream()
                    .filter(e -> e.getName().matches("(.*/)?book[^/]*\\.svg"))
                    .toList();
            assertThat(names)
                    .contains("book.svg")
                    .isSorted()
                    .containsExactlyInAnyOrderElementsOf(entries.stream()
                            .map(e -> e.getName().substring(e.getName().lastIndexOf('/') + 1))
                            .toList());

            for (var entry : entries) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                try (InputStream expected = zip.getInputStream(entry)) {
                    mvc.perform(get("/icons/{name}", name))
                            .andExpect(status().isOk())
                            .andExpect(content().contentType("image/svg+xml"))
                            .andExpect(content().bytes(expected.readAllBytes()));
                }
            }
        }
    }

    @Test
    void otherIconsAreNotFound() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }
}
