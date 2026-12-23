package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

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
    void exportsOnlyTheHeaderWhenThereIsNoBook() throws Exception {
        assertThat(export()).isEqualTo(EXPORT_HEADER);
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = library.addBook(new BookRequest("Dune", "Frank Herbert")).id();
        long miserables = library.addBook(new BookRequest("Les Misérables 📖", "Victor Hugo")).id();
        library.borrowBook(dune, "Alice");

        assertThat(export()).isEqualTo(EXPORT_HEADER
                + dune + ",Dune,Frank Herbert,false\r\n"
                + miserables + ",Les Misérables 📖,Victor Hugo,true\r\n");
    }

    @Test
    void quotesExportedValuesWhenNeeded() throws Exception {
        long id = library.addBook(new BookRequest("The \"Best\" of\nCSV", "Doe, Jane")).id();

        assertThat(export()).isEqualTo(EXPORT_HEADER
                + id + ",\"The \"\"Best\"\" of\nCSV\",\"Doe, Jane\",true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String lineBreak) throws Exception {
        String csv = String.join(lineBreak,
                "title,author",
                "Les Misérables 📖,Victor Hugo",
                "\"The \"\"Best\"\" of\nCSV\",\"Doe, Jane\"",
                "");

        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 2}", JsonCompareMode.STRICT));

        assertThat(library.listBooks())
                .extracting(BookDto::title, BookDto::author, BookDto::available)
                .containsExactly(
                        tuple("Les Misérables 📖", "Victor Hugo", true),
                        tuple("The \"Best\" of\nCSV", "Doe, Jane", true));
    }

    @Test
    void importsFileStartingWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n").andExpect(status().isCreated());

        assertThat(books.count()).isEqualTo(1);
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 0}", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            ",Someone",
            "Emma,",
            "Emma,\"  \"",
            "  ,Someone",
            "Emma"})
    void importsNothingWhenAnyValueIsMissingOrBlank(String invalidLine) throws Exception {
        expectNothingImported(invalidLine, 422);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Emma,Jane Austen,1815",
            "\"Emma,Jane Austen",
            "\"Emma\"x,Jane Austen"})
    void importsNothingWhenAnyLineIsMalformed(String invalidLine) throws Exception {
        expectNothingImported(invalidLine, 400);
    }

    @Test
    void importsNothingWhenAnyValueIsTooLong() throws Exception {
        expectNothingImported("t".repeat(256) + ",Someone", 400);
        expectNothingImported("t".repeat(256) + ",", 422);
    }

    private void expectNothingImported(String invalidLine, int expectedStatus) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + invalidLine + "\nUlysses,James Joyce\n")
                .andExpect(status().is(expectedStatus));

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\n", "Dune,Frank Herbert\n", "author,title\nFrank Herbert,Dune\n"})
    void rejectsImportWithoutHeader(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportOfAnotherContentType() throws Exception {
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

    /** Sends no charset, as most clients do. */
    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(StandardCharsets.UTF_8)));
    }

}
