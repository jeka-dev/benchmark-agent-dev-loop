package library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest
@AutoConfigureMockMvc
class GenresTest {

    @Autowired
    private MockMvc mvc;

    /** Compares with the file rather than with fixed values, so that adding a genre needs no change here. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        var expected = JsonMapper.shared().readTree(Path.of("catalog/genres.json").toFile());
        for (var node : expected) {
            var genre = (ObjectNode) node;
            genre.remove("restricted");
            if (!genre.has("minAge")) {
                genre.putNull("minAge");
            }
        }

        mvc.perform(get("/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
    }
}
