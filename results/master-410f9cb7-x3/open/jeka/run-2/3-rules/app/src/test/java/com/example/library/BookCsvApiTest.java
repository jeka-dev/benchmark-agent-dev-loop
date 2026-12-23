package com.example.library;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"));

        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = library.addBook("Dune", "Frank Herbert").getId();
        long miserables = library.addBook("Les Misérables 日本", "Victor Hugo").getId();
        library.borrowBook(dune, "Alice");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,false\r\n"
                + miserables + ",Les Misérables 日本,Victor Hugo,true\r\n");
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long quoted = library.addBook("The \"Best\" of", "Herbert, Frank").getId();
        long multiline = library.addBook("Two\nlines", "Anonymous").getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + quoted + ",\"The \"\"Best\"\" of\",\"Herbert, Frank\",true\r\n"
                + multiline + ",\"Two\nlines\",Anonymous,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables,Victor Hugo
                "The ""Best"" of","Herbert, Frank"
                "Two
                lines",Anonymous
                """)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}", JsonCompareMode.STRICT));

        assertThat(library.listBooks())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("The \"Best\" of", "Herbert, Frank", true),
                        tuple("Two\nlines", "Anonymous", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "\uFEFFtitle,author\nDune,Frank Herbert\n\n"})
    void importsCommonCsvVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated());

        assertThat(library.listBooks())
                .extracting(Book::getTitle, Book::getAuthor)
                .containsExactly(tuple("Dune", "Frank Herbert"));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 0}", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\"\"\n",
            // missing value
            "title,author\nDune,Frank Herbert\nEmma\n"})
    void importsNothingWhenAValueIsBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // too many values
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            // unclosed quote
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            // wrong or missing header
            "author,title\nFrank Herbert,Dune\n",
            "Dune,Frank Herbert\n",
            ""})
    void importsNothingFromInvalidCsv(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenAValueIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Jane Austen\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export")).andReturn().getResponse().getContentAsString(UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType(MediaType.parseMediaType("text/csv"))
                .content(csv.getBytes(UTF_8)));
    }

}
