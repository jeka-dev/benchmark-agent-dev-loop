package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.InputStream;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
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
    void servesTheSortedIndexAndEveryBookIconUnchanged() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(json, "$");

        // The archive downloaded by the build is the reference.
        try (ZipFile zip = new ZipFile("target/downloads/bootstrap-icons.zip")) {
            List<String> expected = zip.stream()
                    .map(entry -> entry.getName().substring(entry.getName().lastIndexOf('/') + 1))
                    .filter(name -> name.startsWith("book") && name.endsWith(".svg"))
                    .sorted()
                    .toList();
            assertThat(names).contains("book.svg").containsExactlyElementsOf(expected);

            for (String name : names) {
                ZipEntry entry = zip.getEntry("bootstrap-icons-1.11.3/" + name);
                try (InputStream original = zip.getInputStream(entry)) {
                    mvc.perform(get("/icons/{name}", name))
                            .andExpect(status().isOk())
                            .andExpect(content().contentType("image/svg+xml"))
                            .andExpect(content().bytes(original.readAllBytes()));
                }
            }
        }
    }

    @Test
    void doesNotServeOtherIcons() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }
}
