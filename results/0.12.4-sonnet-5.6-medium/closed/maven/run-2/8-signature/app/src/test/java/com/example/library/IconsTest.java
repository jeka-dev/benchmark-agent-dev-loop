package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** The icons come from the archive that the build downloads. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    MockMvc mvc;

    @Test
    void servesExactlyTheBookIconsOfTheArchiveUnchanged() throws Exception {
        String index = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/json"))
                .andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(index, "$");

        try (var zip = new ZipFile("target/icons-download/bootstrap-icons.zip")) {
            var expected = zip.stream()
                    .filter(entry -> entry.getName().matches("(.*/)?book[^/]*\\.svg"))
                    .sorted((a, b) -> fileName(a.getName()).compareTo(fileName(b.getName())))
                    .toList();
            assertThat(names)
                    .contains("book.svg")
                    .containsExactlyElementsOf(expected.stream().map(e -> fileName(e.getName())).toList());

            for (var entry : expected) {
                byte[] served = mvc.perform(get("/icons/{name}", fileName(entry.getName())))
                        .andExpect(status().isOk())
                        .andExpect(content().contentType("image/svg+xml"))
                        .andReturn().getResponse().getContentAsByteArray();
                assertThat(served).isEqualTo(zip.getInputStream(entry).readAllBytes());
            }
        }
    }

    @Test
    void doesNotServeOtherIcons() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }

    private static String fileName(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
