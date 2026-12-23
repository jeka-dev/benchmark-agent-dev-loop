package org.example.library;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks the icons embedded by the build (see jeka-src/Custom.java). */
@SpringBootTest
@AutoConfigureMockMvc
class IconsApiTest {

    /** SHA-256 of book.svg in the Bootstrap Icons 1.11.3 archive. */
    private static final String BOOK_SVG_SHA256 = "ae330ec1609b0a49ba94635e80eeffaf380e1a619affcc3881066407fadcdafb";

    @Autowired
    private MockMvc mvc;

    @Test
    void servesIconUnchanged() throws Exception {
        byte[] icon = mvc.perform(get("/icons/book.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andReturn().getResponse().getContentAsByteArray();
        byte[] sha256 = MessageDigest.getInstance("SHA-256").digest(icon);
        assertThat(HexFormat.of().formatHex(sha256)).isEqualTo(BOOK_SVG_SHA256);
    }

    @Test
    void servesSortedIndexOfTheIcons() throws Exception {
        List<String> names = index();
        assertThat(names)
                .hasSize(20)
                .isSorted()
                .doesNotHaveDuplicates()
                .contains("book.svg", "bookmark-star-fill.svg", "bookshelf.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"));
    }

    @Test
    void servesAllIconsOfTheIndex() throws Exception {
        for (String name : index()) {
            mvc.perform(get("/icons/{name}", name)).andExpect(status().isOk());
        }
    }

    @Test
    void otherIconsAreNotEmbedded() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
        mvc.perform(get("/icons/journal-bookmark.svg")).andExpect(status().isNotFound());
    }

    private List<String> index() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$");
    }

}
