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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    MockMvc mvc;

    @Test
    void servesExactlyTheBookIconsUnchanged() throws Exception {
        String index = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(index, "$");

        // The archive downloaded by the build is the reference.
        try (ZipFile zip = new ZipFile("target/bootstrap-icons.zip")) {
            List<String> expected = zip.stream()
                    .map(entry -> entry.getName().substring(entry.getName().lastIndexOf('/') + 1))
                    .filter(name -> name.startsWith("book") && name.endsWith(".svg"))
                    .sorted()
                    .toList();
            assertThat(names).contains("book.svg").containsExactlyElementsOf(expected);

            for (String name : names) {
                byte[] served = mvc.perform(get("/icons/{name}", name))
                        .andExpect(status().isOk())
                        .andExpect(content().contentType("image/svg+xml"))
                        .andReturn().getResponse().getContentAsByteArray();
                var entry = zip.stream().filter(e -> e.getName().endsWith("/" + name)).findFirst().orElseThrow();
                assertThat(served).as(name).isEqualTo(zip.getInputStream(entry).readAllBytes());
            }
        }
    }

    @Test
    void otherIconsAreNotFound() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }
}
