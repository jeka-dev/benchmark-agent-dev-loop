package com.example.library;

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
import org.springframework.http.MediaType;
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
        long dune = books.save(new Book("Dune", "Frank Herbert")).getId();
        long miserables = books.save(new Book("Les Misérables", "Victor Hugo")).getId();
        mvc.perform(post("/books/{id}/loans", dune)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"borrower\": \"Alice\"}"))
                .andExpect(status().isCreated());

        assertThat(export()).isEqualTo(
                "id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,false\r\n"
                + miserables + ",Les Misérables,Victor Hugo,true\r\n");
    }

    @Test
    void quotesSpecialCharactersOnExport() throws Exception {
        long comma = books.save(new Book("Me, Myself", "A")).getId();
        long quote = books.save(new Book("The \"Best\"", "B")).getId();
        long lineBreak = books.save(new Book("Two\nlines", "C")).getId();

        assertThat(export()).isEqualTo(
                "id,title,author,available\r\n"
                + comma + ",\"Me, Myself\",A,true\r\n"
                + quote + ",\"The \"\"Best\"\"\",B,true\r\n"
                + lineBreak + ",\"Two\nlines\",C,true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String lineBreak) throws Exception {
        importCsv(String.join(lineBreak,
                "title,author",
                "Les Misérables,Victor Hugo",
                "\"Me, \"\"Myself\"\"\",\"Two\nlines\"",
                ""))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("Me, \"Myself\"", "Two\nlines", true));
    }

    @Test
    void importsFileStartingWithByteOrderMarkAndWithoutFinalLineBreak() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Emma,",
            ",Jane Austen",
            "  ,Jane Austen",
            "Emma,\"  \"",
            "",
            "Emma",
            "Emma,,1815",
    })
    void importsNothingWhenAnyTitleOrAuthorIsMissingOrBlank(String invalidLine) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + invalidLine + "\nUlysses,James Joyce\n")
                .andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Emma,Jane Austen,1815", "\"Emma,Jane Austen"})
    void importsNothingWhenAnyLineIsMalformed(String invalidLine) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + invalidLine + "\nUlysses,James Joyce\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenAnyValueIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Dune,Frank Herbert\n", "author,title\nFrank Herbert,Dune\n", "title\nDune\n"})
    void rejectsImportWithoutExpectedHeader(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /** Sends the CSV as UTF-8, without declaring the charset, as most clients do. */
    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }

}
