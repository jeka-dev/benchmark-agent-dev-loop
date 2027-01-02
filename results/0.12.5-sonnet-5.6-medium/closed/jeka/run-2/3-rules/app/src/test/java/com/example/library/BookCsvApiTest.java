package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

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

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exportsHeaderOnlyWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsQuotedUtf8Values() throws Exception {
        Book first = books.save(new Book("Dune, Part \"One\"", "Herbert\nFrank"));
        Book second = books.save(new Book("L'Étranger", "Camus 🖋"));

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + first.getId() + ",\"Dune, Part \"\"One\"\"\",\"Herbert\nFrank\",true\r\n"
                + second.getId() + ",L'Étranger,Camus 🖋,true\r\n");
    }

    @Test
    void exportsBorrowedBookAsUnavailable() throws Exception {
        Book book = books.save(new Book("Dune", "Herbert"));
        mvc.perform(post("/books/" + book.getId() + "/loans")
                        .contentType("application/json").content("{\"borrower\":\"Ada\"}"))
                .andExpect(status().isCreated());

        assertThat(export()).endsWith(book.getId() + ",Dune,Herbert,false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("\uFEFFtitle,author\r\n\"Dune, Part \"\"One\"\"\",\"Herbert\r\nFrank\"\r\nL'Étranger,Camus\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Dune, Part \"One\"", "Herbert\r\nFrank", true),
                        tuple("L'Étranger", "Camus", true));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n ,Camus\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\nEmma\n",
            "title,author\nDune,Herbert\n,Austen,extra\n",
            "title,author\nDune,Herbert,extra\nEmma,\n",
            "",
            "\n\n"
    })
    void rejectsWholeFileOnMissingOrBlankValue(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n",
            "author,title\nHerbert,Dune\n",
            "Dune,Herbert\n"
    })
    void rejectsWholeMalformedFile(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongValue() throws Exception {
        importCsv("title,author\nDune,Herbert\n" + "a".repeat(256) + ",Camus\n").andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        byte[] latin1 = "title,author\nL'Étranger,Camus\n".getBytes(StandardCharsets.ISO_8859_1);
        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
