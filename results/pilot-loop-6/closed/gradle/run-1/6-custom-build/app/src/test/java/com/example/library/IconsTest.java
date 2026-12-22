package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Checks the icons which the fetchIcons task of the build embeds in the application. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void servesIconUnchanged() throws Exception {
        byte[] icon = mvc.perform(get("/icons/book.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andReturn().getResponse().getContentAsByteArray();

        // SHA-256 of book.svg in the original archive
        assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(icon)))
                .isEqualTo("ae330ec1609b0a49ba94635e80eeffaf380e1a619affcc3881066407fadcdafb");
    }

    @Test
    void servesSortedIndexOfTheBookIcons() throws Exception {
        assertThat(index())
                .hasSize(20)
                .contains("book.svg", "bookmark.svg", "bookshelf.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"))
                .isSorted();
    }

    @Test
    void servesEveryIconOfTheIndex() throws Exception {
        for (String name : index()) {
            mvc.perform(get("/icons/{name}", name))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType("image/svg+xml"));
        }
    }

    @Test
    void doesNotEmbedOtherIcons() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }

    private List<String> index() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$");
    }
}
