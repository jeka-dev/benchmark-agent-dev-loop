package library;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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

    private static final String EXPORT_HEADER = "id,title,author,available\r\n";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private LibraryService library;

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
    void exportsOnlyHeaderWhenEmpty() throws Exception {
        assertEquals(EXPORT_HEADER, export());
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = library.addBook("Dune", "Frank Herbert").getId();
        long miserables = library.addBook("Les Misérables", "Victor Hugo").getId();
        library.borrowBook(dune, "Alice");

        assertEquals(EXPORT_HEADER
                + dune + ",Dune,Frank Herbert,false\r\n"
                + miserables + ",Les Misérables,Victor Hugo,true\r\n", export());
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long id = library.addBook("The \"Best\"\nof", "Doe, John").getId();

        assertEquals(EXPORT_HEADER + id + ",\"The \"\"Best\"\"\nof\",\"Doe, John\",true\r\n", export());
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\nLes Misérables,Victor Hugo\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 2}"));

        assertEquals(List.of("Dune|Frank Herbert|true", "Les Misérables|Victor Hugo|true"), storedBooks());
    }

    @Test
    void importsQuotedValues() throws Exception {
        importCsv("title,author\r\n\"The \"\"Best\"\"\nof\",\"Doe, John\"\r\n").andExpect(status().isCreated());

        assertEquals(List.of("The \"Best\"\nof|Doe, John|true"), storedBooks());
    }

    @Test
    void importIgnoresByteOrderMarkAndEmptyLines() throws Exception {
        importCsv("\uFEFFtitle,author\r\nDune,Frank Herbert\r\n\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importUsesDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nLes Misérables,Victor Hugo".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());

        assertEquals(List.of("Les Misérables|Victor Hugo|true"), storedBooks());
    }

    @Test
    void importsNothingWhenOnlyHeader() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n"})
    void rejectsWholeImportWhenInvalid(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"})
    void rejectsWholeImportWhenValueIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @Test
    void rejectsImportOfTooLongTitle() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(1001) + ",Jane Austen\n")
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void rejectsImportOfInvalidUtf8() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void rejectsImportOfOtherContentType() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return importCsv(csv.getBytes(StandardCharsets.UTF_8));
    }

    private ResultActions importCsv(byte[] csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv));
    }

    private List<String> storedBooks() {
        return library.listBooks().stream()
                .map(book -> book.getTitle() + "|" + book.getAuthor() + "|" + book.isAvailable())
                .toList();
    }

}
