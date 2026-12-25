package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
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

    private static final Path ARCHIVE = Path.of("target/icons/bootstrap-icons-1.11.3.zip");

    @Autowired
    private MockMvc mvc;

    @Test
    void indexListsTheBookIconsInAlphabeticalOrder() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();

        List<String> names = JsonPath.read(json, "$");
        assertThat(names)
                .contains("book.svg", "bookshelf.svg")
                .containsExactlyElementsOf(bookIconsInArchive().keySet());
    }

    @Test
    void servesTheIconsUnchanged() throws Exception {
        for (Map.Entry<String, byte[]> icon : bookIconsInArchive().entrySet()) {
            mvc.perform(get("/icons/" + icon.getKey()))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType("image/svg+xml"))
                    .andExpect(content().bytes(icon.getValue()));
        }
    }

    @Test
    void otherIconsAreNotEmbedded() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
        mvc.perform(get("/icons/journal-bookmark.svg")).andExpect(status().isNotFound());
    }

    private static TreeMap<String, byte[]> bookIconsInArchive() throws Exception {
        TreeMap<String, byte[]> icons = new TreeMap<>();
        try (ZipFile zip = new ZipFile(ARCHIVE.toFile())) {
            for (ZipEntry entry : zip.stream().toList()) {
                String name = entry.getName().substring(entry.getName().lastIndexOf('/') + 1);
                if (name.startsWith("book") && name.endsWith(".svg")) {
                    icons.put(name, zip.getInputStream(entry).readAllBytes());
                }
            }
        }
        return icons;
    }
}
