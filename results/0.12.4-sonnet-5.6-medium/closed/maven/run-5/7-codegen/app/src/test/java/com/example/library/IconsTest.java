package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    MockMvc mvc;

    @Test
    void servesExactlyTheBookIconsOfTheArchiveUnchanged() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        List<String> index = JsonPath.read(json, "$");

        // The archive downloaded and verified by the build.
        try (var zip = new ZipFile(Path.of("target/icons-download/bootstrap-icons.zip").toFile())) {
            var expected = zip.stream()
                    .filter(entry -> entry.getName().matches("(.*/)?book[^/]*\\.svg"))
                    .sorted((a, b) -> a.getName().compareTo(b.getName()))
                    .toList();
            assertThat(index)
                    .contains("book.svg")
                    .containsExactlyElementsOf(expected.stream()
                            .map(entry -> entry.getName().substring(entry.getName().lastIndexOf('/') + 1))
                            .toList());
            for (int i = 0; i < index.size(); i++) {
                byte[] served = mvc.perform(get("/icons/{name}", index.get(i)))
                        .andExpect(status().isOk())
                        .andExpect(content().contentType("image/svg+xml"))
                        .andReturn().getResponse().getContentAsByteArray();
                try (var original = zip.getInputStream(expected.get(i))) {
                    assertThat(served).isEqualTo(original.readAllBytes());
                }
            }
        }
    }

    @Test
    void doesNotServeOtherIcons() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }
}
