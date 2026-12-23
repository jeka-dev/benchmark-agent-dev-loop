package com.example.library;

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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks the CSV export and import of the books. */
@SpringBootTest
@AutoConfigureMockMvc
class BookCsvApiTest {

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
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertEquals("id,title,author,available\r\n", export());
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = library.createBook("Dune", "Frank Herbert").getId();
        long emma = library.createBook("Emma", "Jane Austen").getId();
        library.borrowBook(emma, "Alice");

        assertEquals("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + emma + ",Emma,Jane Austen,false\r\n", export());
    }

    @Test
    void exportQuotesSpecialValues() throws Exception {
        long comma = library.createBook("Eats, Shoots & Leaves", "Lynne Truss").getId();
        long quote = library.createBook("The \"Best\" Of", "A").getId();
        long lineBreak = library.createBook("Two\nlines", "B").getId();

        assertEquals("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Of\",A,true\r\n"
                + lineBreak + ",\"Two\nlines\",B,true\r\n", export());
    }

    @Test
    void exportIsEncodedInUtf8() throws Exception {
        long id = library.createBook("L'Étranger 异乡人", "Albert Camus").getId();

        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();

        assertArrayEquals(("id,title,author,available\r\n" + id + ",L'Étranger 异乡人,Albert Camus,true\r\n")
                .getBytes(StandardCharsets.UTF_8), body);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String lineBreak) throws Exception {
        importCsv(String.join(lineBreak, "title,author", "Dune,Frank Herbert", "L'Étranger,Albert Camus", ""))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"imported\": 2}"));

        assertBooks("Dune|Frank Herbert", "L'Étranger|Albert Camus");
        assertTrue(library.listBooks().stream().allMatch(Book::isAvailable));
    }

    @Test
    void importsQuotedValues() throws Exception {
        importCsv("""
                title,author
                "Eats, Shoots & Leaves","Truss, Lynne"
                "The ""Best"" Of",A
                "Two
                lines",B""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(3));

        assertBooks("Eats, Shoots & Leaves|Truss, Lynne", "The \"Best\" Of|A", "Two\nlines|B");
    }

    @Test
    void importsFileStartingWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n").andExpect(status().isCreated());

        assertBooks("Dune|Frank Herbert");
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenAValueIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane,Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "Dune,Frank Herbert\nEmma,Jane Austen\n",
            "author,title\nFrank Herbert,Dune\n",
            "\n",
            ""
    })
    void importsNothingFromInvalidCsv(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertEquals(0, books.count());
    }

    @Test
    void importsNothingWhenAValueIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",A\n").andExpect(status().isBadRequest());

        assertEquals(0, books.count());
    }

    @Test
    void importAcceptsOnlyCsv() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv").content(csv.getBytes(StandardCharsets.UTF_8)));
    }

    private void assertBooks(String... titlesAndAuthors) {
        assertEquals(List.of(titlesAndAuthors),
                library.listBooks().stream().map(b -> b.getTitle() + "|" + b.getAuthor()).toList());
    }

}
