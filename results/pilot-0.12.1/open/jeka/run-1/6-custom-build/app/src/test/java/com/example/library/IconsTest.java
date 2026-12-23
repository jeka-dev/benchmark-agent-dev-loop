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

/** Checks the icons embedded by the build (see jeka-src/Icons.java). */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    /** Of the file in the archive of Bootstrap Icons 1.11.3. */
    private static final String BOOK_SHA_256 = "ae330ec1609b0a49ba94635e80eeffaf380e1a619affcc3881066407fadcdafb";

    @Autowired
    private MockMvc mvc;

    @Test
    void servesUnchangedIcon() throws Exception {
        byte[] icon = mvc.perform(get("/icons/book.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml"))
                .andReturn().getResponse().getContentAsByteArray();

        byte[] checksum = MessageDigest.getInstance("SHA-256").digest(icon);
        assertThat(HexFormat.of().formatHex(checksum)).isEqualTo(BOOK_SHA_256);
    }

    @Test
    void servesSortedIndexOfIcons() throws Exception {
        String index = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();

        List<String> names = JsonPath.read(index, "$");
        assertThat(names).hasSize(20).isSorted().doesNotHaveDuplicates()
                .contains("book.svg", "bookmark.svg", "bookshelf.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"));
        for (String name : names) {
            mvc.perform(get("/icons/{name}", name)).andExpect(status().isOk());
        }
    }

    @Test
    void doesNotServeOtherIcons() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }

}
