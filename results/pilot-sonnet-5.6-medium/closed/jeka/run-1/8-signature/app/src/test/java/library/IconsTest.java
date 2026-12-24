package library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** The icons are added by the build, see jeka-src/Custom.java. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void servesTheIndexAndEveryIconItLists() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        List<String> names = JsonPath.read(json, "$");

        assertThat(names).contains("book.svg").isSorted().doesNotHaveDuplicates()
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"));
        for (String name : names) {
            String svg = mvc.perform(get("/icons/{name}", name))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType("image/svg+xml"))
                    .andReturn().getResponse().getContentAsString();
            assertThat(svg).startsWith("<svg");
        }
    }

    @Test
    void doesNotEmbedOtherIcons() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }
}
