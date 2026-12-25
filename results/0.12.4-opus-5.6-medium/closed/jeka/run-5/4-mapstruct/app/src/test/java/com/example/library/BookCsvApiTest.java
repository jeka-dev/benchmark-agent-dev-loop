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
    void export_empty_returnsTheHeaderOnly() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void export_returnsOneLinePerBook() throws Exception {
        long dune = library.createBook("Dune", "Frank Herbert").getId();
        long miserables = library.createBook("Les Misérables", "Victor Hugo").getId();
        library.borrowBook(miserables, "Alice");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + miserables + ",Les Misérables,Victor Hugo,false\r\n");
    }

    @Test
    void export_quotesSpecialCharacters() throws Exception {
        long id = library.createBook("The \"Best\"\nof", "Herbert, Frank").getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + id + ",\"The \"\"Best\"\"\nof\",\"Herbert, Frank\",true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void import_createsTheBooks(String eol) throws Exception {
        String csv = String.join(eol, "title,author", "Les Misérables,Victor Hugo",
                "\"The \"\"Best\"\"\nof\",\"Herbert, Frank\"", "");

        expectImported(importCsv(csv), 2);

        assertThat(library.listBooks())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("The \"Best\"\nof", "Herbert, Frank", true));
    }

    @Test
    void import_headerOnly_importsNothing() throws Exception {
        expectImported(importCsv("title,author\n"), 0);
    }

    @Test
    void import_acceptsAByteOrderMark() throws Exception {
        expectImported(importCsv("\uFEFFtitle,author\nDune,Frank Herbert"), 1);
    }

    @Test
    void import_usesTheCharsetOfTheRequest() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nLes Misérables,Victor Hugo".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(library.listBooks()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n"})
    void import_invalid_returns400AndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n"})
    void import_missingValue_returns422AndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().is(422));

        assertThat(books.count()).isZero();
    }

    @Test
    void import_titleTooLong_returns400AndImportsNothing() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void import_invalidUtf8_returns400() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv")
                        .content("title,author\nLes Misérables,Victor Hugo".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());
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
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }

    private static void expectImported(ResultActions result, int count) throws Exception {
        result.andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": " + count + "}", JsonCompareMode.STRICT));
    }
}
