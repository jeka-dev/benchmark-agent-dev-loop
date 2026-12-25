package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class BookCsvApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Autowired
    LibraryService library;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exportsOnlyHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooks() throws Exception {
        long plain = library.addBook("Les Misérables", "Victor Hugo").getId();
        long comma = library.addBook("Dune", "Herbert, Frank").getId();
        long quote = library.addBook("The \"Best\"", "A\nB").getId();
        library.borrowBook(comma, "Alice");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain + ",Les Misérables,Victor Hugo,true\r\n"
                + comma + ",Dune,\"Herbert, Frank\",false\r\n"
                + quote + ",\"The \"\"Best\"\"\",\"A\nB\",true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String eol) throws Exception {
        String csv = String.join(eol, "title,author", "Les Misérables,Victor Hugo",
                "\"The \"\"Best\"\"\",\"Herbert, Frank\"", "\"Two\nlines\",Someone", "");

        importCsv(csv.getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}"));

        assertThat(library.listBooks())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("The \"Best\"", "Herbert, Frank", true),
                        tuple("Two\nlines", "Someone", true));
    }

    @Test
    void importsFileWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Herbert".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsCharsetOfContentType() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nÉmile,Rousseau".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());
        assertThat(library.listBooks()).extracting(Book::getTitle).containsExactly("Émile");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,1815\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n"})
    void rejectsInvalidCsvAsAWhole(String csv) throws Exception {
        importCsv(csv.getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n  ,Austen\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\nEmma,\"\"\n",
            "title,author\nDune,Herbert\nEmma\n"})
    void rejectsMissingValueAsAWhole(String csv) throws Exception {
        importCsv(csv.getBytes(StandardCharsets.UTF_8)).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongValue() throws Exception {
        String csv = "title,author\nDune,Herbert\n" + "x".repeat(256) + ",Someone\n";
        importCsv(csv.getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedUtf8() throws Exception {
        importCsv("title,author\nÉmile,Rousseau".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(byte[] csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv));
    }
}
