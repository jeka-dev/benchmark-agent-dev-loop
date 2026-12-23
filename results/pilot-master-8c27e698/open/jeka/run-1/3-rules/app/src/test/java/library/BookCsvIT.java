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
class BookCsvIT {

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
    void export_emptyLibrary_returnsHeaderOnly() throws Exception {
        assertEquals("id,title,author,available\r\n", export());
    }

    @Test
    void export_returnsOneLinePerBook() throws Exception {
        long dune = library.addBook("Dune", "Frank Herbert").getId();
        long miserables = library.addBook("Les Misérables", "Victor Hugo").getId();
        library.borrowBook(dune, "Alice");

        assertEquals("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,false\r\n"
                + miserables + ",Les Misérables,Victor Hugo,true\r\n", export());
    }

    @Test
    void export_quotesSpecialCharacters() throws Exception {
        long id = library.addBook("Eats, Shoots & Leaves", "Lynne \"L\" Truss").getId();
        long multiline = library.addBook("Two\nlines", "Someone").getId();

        assertEquals("id,title,author,available\r\n"
                + id + ",\"Eats, Shoots & Leaves\",\"Lynne \"\"L\"\" Truss\",true\r\n"
                + multiline + ",\"Two\nlines\",Someone,true\r\n", export());
    }

    @Test
    void import_createsBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables,Victor Hugo
                "Eats, Shoots & Leaves","Lynne ""L"" Truss"
                "Two
                lines",Someone
                """)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"imported\": 3}"));

        List<Book> imported = library.listBooks();
        assertEquals(List.of("Les Misérables", "Eats, Shoots & Leaves", "Two\nlines"),
                imported.stream().map(Book::getTitle).toList());
        assertEquals(List.of("Victor Hugo", "Lynne \"L\" Truss", "Someone"),
                imported.stream().map(Book::getAuthor).toList());
        assertEquals(List.of(true, true, true), imported.stream().map(Book::isAvailable).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "\uFEFFtitle,author\nDune,Frank Herbert\n"})
    void import_acceptsUsualFileVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
        assertEquals("Dune", library.listBooks().getFirst().getTitle());
    }

    @Test
    void import_headerOnly_importsNothing() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"})
    void import_missingValue_returns422AndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            ""})
    void import_malformed_returns400AndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void import_tooLongTitleAndMissingAuthor_returns422() throws Exception {
        importCsv("title,author\n" + "x".repeat(256) + ",\n").andExpect(status().isUnprocessableContent());
    }

    @Test
    void import_tooLongTitle_returns400AndImportsNothing() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void import_notCsv_returns415() throws Exception {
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
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }

}
