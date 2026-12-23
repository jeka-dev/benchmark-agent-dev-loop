package library;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests the icons embedded by the build, see jeka-src/Custom.java. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    /** Checksum of book.svg in the Bootstrap Icons 1.11.3 archive. */
    private static final String BOOK_SVG_SHA256 = "ae330ec1609b0a49ba94635e80eeffaf380e1a619affcc3881066407fadcdafb";

    @Autowired
    private MockMvc mvc;

    @Test
    void servesAnIconUnchanged() throws Exception {
        byte[] icon = mvc.perform(get("/icons/book.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andReturn().getResponse().getContentAsByteArray();

        assertEquals(BOOK_SVG_SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(icon)));
    }

    @Test
    void theIndexListsTheBookIconsInOrder() throws Exception {
        String index = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(index, "$");

        assertEquals(20, names.size());
        assertEquals(names.stream().sorted().toList(), names);
        for (String name : names) {
            assertTrue(name.startsWith("book") && name.endsWith(".svg"), name);
            mvc.perform(get("/icons/{name}", name)).andExpect(status().isOk());
        }
    }

    @Test
    void otherIconsAreNotEmbedded() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }

}
