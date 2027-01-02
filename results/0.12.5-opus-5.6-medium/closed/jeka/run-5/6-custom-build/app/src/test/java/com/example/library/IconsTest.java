package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** The icons are embedded by the build: see jeka-src/Custom.java. */
@SpringBootTest
@AutoConfigureMockMvc
class IconsTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void servesIcon() {
        assertThat(get("/icons/book.svg")).hasStatusOk().hasContentType("image/svg+xml")
                .bodyText().startsWith("<svg").contains("bi bi-book\"");
    }

    @Test
    void servesSortedIndexOfAvailableIcons() throws Exception {
        MvcTestResult index = get("/icons/index.json");
        assertThat(index).hasStatusOk().hasContentType("application/json");

        List<String> names = JsonPath.read(index.getResponse().getContentAsString(), "$");
        assertThat(names).contains("book.svg", "bookmark.svg", "bookshelf.svg")
                .isSorted()
                .doesNotHaveDuplicates()
                .allSatisfy(name -> {
                    assertThat(name).startsWith("book").endsWith(".svg");
                    assertThat(get("/icons/" + name)).hasStatusOk();
                });
    }

    @Test
    void doesNotServeOtherIcons() {
        assertThat(get("/icons/alarm.svg")).hasStatus(404);
    }

    private MvcTestResult get(String uri) {
        return mvc.get().uri(uri).exchange();
    }
}
