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

@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    /** The archive that the build downloaded and verified. */
    private static final Path ARCHIVE = Path.of("target/downloads/bootstrap-icons-1.11.3.zip");

    @Autowired
    private MockMvc mvc;

    @Test
    void servesExactlyTheBookIconsUnchangedAndSorted() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/json"))
                .andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(json, "$");

        try (ZipFile zip = new ZipFile(ARCHIVE.toFile())) {
            List<String> expected = zip.stream()
                    .map(entry -> entry.getName().substring(entry.getName().lastIndexOf('/') + 1))
                    .filter(name -> name.startsWith("book") && name.endsWith(".svg"))
                    .sorted()
                    .toList();
            assertThat(names).contains("book.svg").containsExactlyElementsOf(expected);

            for (String name : names) {
                byte[] original = zip.getInputStream(zip.getEntry("bootstrap-icons-1.11.3/" + name)).readAllBytes();
                mvc.perform(get("/icons/{name}", name))
                        .andExpect(status().isOk())
                        .andExpect(content().contentType("image/svg+xml"))
                        .andExpect(content().bytes(original));
            }
        }
    }

    @Test
    void doesNotServeOtherIcons() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }
}
