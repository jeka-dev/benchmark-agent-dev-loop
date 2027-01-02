package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Checks the icons served against the archive that the build downloaded. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    MockMvc mvc;

    @Test
    void servesExactlyTheBookIconsUnchanged() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/json"))
                .andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(json, "$");

        try (var zip = new ZipFile(Path.of("target/icons-download/icons.zip").toFile())) {
            var expected = zip.stream()
                    .filter(entry -> entry.getName().matches("(.*/)?book[^/]*\\.svg"))
                    .toList();
            assertThat(names)
                    .contains("book.svg")
                    .containsExactlyElementsOf(expected.stream()
                            .map(entry -> entry.getName().substring(entry.getName().lastIndexOf('/') + 1))
                            .sorted()
                            .toList());

            for (var entry : expected) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                mvc.perform(get("/icons/{name}", name))
                        .andExpect(status().isOk())
                        .andExpect(content().contentType("image/svg+xml"))
                        .andExpect(content().bytes(zip.getInputStream(entry).readAllBytes()));
            }
        }
    }

    @Test
    void otherIconsAreNotEmbedded() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }
}
