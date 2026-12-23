package app;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests the icons that the build downloads and embeds, see jeka-src/Custom.java. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsIT {

    @Autowired
    private MockMvc mvc;

    @Test
    void icon_isServedAsSvg() throws Exception {
        mvc.perform(get("/icons/book.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"))
                .andExpect(content().string(startsWith("<svg")))
                .andExpect(content().string(containsString("class=\"bi bi-book\"")));
    }

    @Test
    void index_listsBookIconsSorted() throws Exception {
        List<String> names = index();

        assertEquals(20, names.size());
        assertEquals(List.of("book-fill.svg", "book-half.svg", "book.svg"), names.subList(0, 3));
        assertEquals("bookshelf.svg", names.getLast());
        assertEquals(names.stream().sorted().toList(), names);
        assertTrue(names.stream().allMatch(name -> name.matches("book.*\\.svg")), names.toString());
    }

    @Test
    void index_listsServedIcons() throws Exception {
        for (String name : index()) {
            mvc.perform(get("/icons/" + name)).andExpect(status().isOk());
        }
    }

    @Test
    void otherIcons_areNotEmbedded() throws Exception {
        mvc.perform(get("/icons/alarm.svg")).andExpect(status().isNotFound());
    }

    private List<String> index() throws Exception {
        String json = mvc.perform(get("/icons/index.json"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$");
    }

}
