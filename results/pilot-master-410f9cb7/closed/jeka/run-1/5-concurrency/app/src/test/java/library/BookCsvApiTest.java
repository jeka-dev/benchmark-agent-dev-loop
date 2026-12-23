package library;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BookCsvApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exportsOnlyTheHeaderOfAnEmptyLibrary() throws Exception {
        assertEquals("id,title,author,available\n", export());
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = save("Dune", "Frank Herbert");
        long miserables = save("Les Misérables", "Victor Hugo");
        mvc.perform(post("/books/{id}/loans", dune)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"borrower\": \"Alice\"}"))
                .andExpect(status().isCreated());

        assertEquals("id,title,author,available\n"
                + dune + ",Dune,Frank Herbert,false\n"
                + miserables + ",Les Misérables,Victor Hugo,true\n", export());
    }

    @Test
    void quotesSpecialCharactersInTheExport() throws Exception {
        long id = save("One, \"Two\"", "First\nSecond");

        assertEquals("id,title,author,available\n"
                + id + ",\"One, \"\"Two\"\"\",\"First\nSecond\",true\n", export());
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables,Victor Hugo
                "One, ""Two""\","First
                Second"
                """)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 2}"));

        assertEquals(List.of("Les Misérables|Victor Hugo", "One, \"Two\"|First\nSecond"), savedBooks());
        mvc.perform(get("/books"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].available").value(true));
    }

    @Test
    void importsAFileSavedByASpreadsheet() throws Exception {
        importCsv("\uFEFFtitle,author\r\nDune,Frank Herbert\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));

        assertEquals(List.of("Dune|Frank Herbert"), savedBooks());
    }

    @Test
    void importsNoBookFromAHeaderAlone() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n"})
    void importsNothingIfATitleOrAnAuthorIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane,Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "author,title\nFrank Herbert,Dune\n",
            "Dune,Frank Herbert\n",
            "\n",
            ""})
    void importsNothingFromAnInvalidFile(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void importsNothingIfATitleIsLongerThanItsColumn() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void tellsWhichBookIsInvalid() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n,Jane Austen\n")
                .andExpect(jsonPath("$.detail").value("Book 2: title must not be blank"));
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv").content(csv.getBytes(StandardCharsets.UTF_8)));
    }

    private long save(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private List<String> savedBooks() {
        return books.findAll(Sort.by("id")).stream()
                .map(book -> book.getTitle() + "|" + book.getAuthor()).toList();
    }

}
