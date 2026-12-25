package com.example.library;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
    void exportsOnlyHeaderWhenEmpty() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void exportsQuotedUtf8Values() throws Exception {
        Book first = books.save(new Book("Emma, or \"Emma\"", "Zoë\nAusten"));
        Book second = books.save(new Book("Dune", "Frank Herbert"));

        byte[] body = mvc.perform(get("/books/export")).andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(body, UTF_8)).isEqualTo("id,title,author,available\r\n"
                + first.getId() + ",\"Emma, or \"\"Emma\"\"\",\"Zoë\nAusten\",true\r\n"
                + second.getId() + ",Dune,Frank Herbert,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\n\"Emma, or \"\"Emma\"\"\",\"Zoë\nAusten\"\r\nDune,Frank Herbert\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("Emma, or \"Emma\"", "Zoë\nAusten", true),
                        org.assertj.core.groups.Tuple.tuple("Dune", "Frank Herbert", true));
    }

    @Test
    void acceptsByteOrderMarkAndMissingFinalNewline() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n",
            "title,author\nDune,Frank Herbert\n\nEmma,Jane Austen\n",
            "title,author\nEmma,Jane,Austen\nDune,\n"
    })
    void importsNothingWhenValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "id,title,author,available\n1,Dune,Frank Herbert,true\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane,Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void importsNothingFromMalformedFile(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsBytesThatAreNotUtf8() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv")
                        .content("title,author\nEmma,Zoë\n".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(UTF_8)));
    }
}
