package app;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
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
class BookCsvIT {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private LibraryService library;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void export_emptyLibrary_returnsHeaderOnly() throws Exception {
        expectExport("id,title,author,available\r\n");
    }

    @Test
    void export_returnsOneLinePerBook() throws Exception {
        long dune = library.createBook("Dune", "Frank Herbert").getId();
        long miserables = library.createBook("Les Misérables 悲惨", "Victor Hugo").getId();
        library.borrowBook(dune, "Alice");

        expectExport("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,false\r\n"
                + miserables + ",Les Misérables 悲惨,Victor Hugo,true\r\n");
    }

    @Test
    void export_quotesSpecialValues() throws Exception {
        long id = library.createBook("Eats, Shoots & \"Leaves\"", "Lynne\nTruss").getId();

        expectExport("id,title,author,available\r\n"
                + id + ",\"Eats, Shoots & \"\"Leaves\"\"\",\"Lynne\nTruss\",true\r\n");
    }

    @Test
    void import_createsBooks() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\nLes Misérables,Victor Hugo\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 2}", JsonCompareMode.STRICT));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].author").value("Frank Herbert"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Les Misérables"));
    }

    @Test
    void import_readsQuotedValuesAndWindowsLineBreaks() throws Exception {
        importCsv("title,author\r\n\"Eats, Shoots & \"\"Leaves\"\"\",\"Lynne\nTruss\"\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));

        Book book = library.listBooks().getFirst();
        assertEquals("Eats, Shoots & \"Leaves\"", book.getTitle());
        assertEquals("Lynne\nTruss", book.getAuthor());
    }

    @ParameterizedTest
    @ValueSource(strings = {"title,author", "title,author\n", "title,author\r\n\r\n"})
    void import_headerOnly_importsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void import_acceptsByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n").andExpect(status().isCreated());
        assertEquals(List.of("Dune"), titles());
    }

    @Test
    void import_usesCharsetOfContentType() throws Exception {
        importCsv("text/csv;charset=ISO-8859-1",
                "title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isCreated());
        assertEquals(List.of("Les Misérables"), titles());
    }

    @Test
    void import_invalidUtf8_returns400() throws Exception {
        importCsv("text/csv", "title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    /** The first book is valid, and must not be imported either. */
    @ParameterizedTest
    @ValueSource(strings = {
            ",Jane Austen",
            "Emma,",
            "  ,Jane Austen",
            "Emma,\" \"",
            "\"\",\"\"",
            "Emma"})
    void import_missingOrBlankValue_returns422AndImportsNothing(String line) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + line + "\n").andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Emma,Jane Austen,1815",
            "\"Emma,Jane Austen",
            "\"Emma\"x,Jane Austen"})
    void import_malformedLine_returns400AndImportsNothing(String line) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + line + "\n").andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void import_tooLongTitleAndBlankAuthor_returns422() throws Exception {
        importCsv("title,author\n" + "x".repeat(256) + ",\n")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Book 1: author must not be blank"));
    }

    @Test
    void import_tooLongTitle_returns400AndImportsNothing() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Jane Austen\n")
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\n", "Dune,Frank Herbert\n", "author,title\nFrank Herbert,Dune\n", "title\nDune\n"})
    void import_wrongHeader_returns400(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void import_notCsv_returns415() throws Exception {
        importCsv("application/json", "{}".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isUnsupportedMediaType());
    }

    private void expectExport(String csv) throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        assertEquals(csv, new String(body, StandardCharsets.UTF_8));
    }

    private ResultActions importCsv(String csv) throws Exception {
        return importCsv("text/csv", csv.getBytes(StandardCharsets.UTF_8));
    }

    private ResultActions importCsv(String contentType, byte[] body) throws Exception {
        return mvc.perform(post("/books/import").contentType(MediaType.parseMediaType(contentType)).content(body));
    }

    private List<String> titles() {
        return library.listBooks().stream().map(Book::getTitle).toList();
    }

}
