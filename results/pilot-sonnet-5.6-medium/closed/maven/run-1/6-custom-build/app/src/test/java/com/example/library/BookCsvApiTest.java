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
import org.springframework.data.domain.Sort;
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
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksWithQuotingInUtf8() throws Exception {
        Book plain = library.addBook("Émile", "Rousseau");
        Book special = library.addBook("Say \"hi\", twice", "Line\nBreak");
        library.borrow(special.getId(), "Ada");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain.getId() + ",Émile,Rousseau,true\r\n"
                + special.getId() + ",\"Say \"\"hi\"\", twice\",\"Line\nBreak\",false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\nÉmile,Rousseau\r\n\"Say \"\"hi\"\", twice\",\"Line\nBreak\"\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Émile", "Rousseau", true),
                        tuple("Say \"hi\", twice", "Line\nBreak", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Herbert",
        "title,author\nDune,Herbert\n",
        "\uFEFFtitle,author\r\nDune,Herbert\r\n"
    })
    void acceptsCommonFileVariations(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "Dune,Herbert\n",
        "author,title\nHerbert,Dune\n",
        "title,author\nDune,Herbert\nEmma,Austen,extra\n",
        "title,author\nDune,Herbert\n\"Emma,Austen\n"
    })
    void rejectsInvalidCsvAndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Herbert\n,Austen\n",
        "title,author\nDune,Herbert\nEmma,\"  \"\n",
        "title,author\nDune,Herbert\n\nEmma,Austen\n",
        "title,author\nDune,Herbert\nEmma\n",
        "title,author\nDune,Herbert\n,Austen,extra\n"
    })
    void rejectsBlankOrMissingValueAndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongValueAndImportsNothing() throws Exception {
        importCsv("title,author\nDune,Herbert\n" + "x".repeat(256) + ",A\n").andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsNonUtf8() throws Exception {
        byte[] latin1 = "title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOtherContentTypes() throws Exception {
        mvc.perform(post("/books/import").contentType("text/plain").content("title,author\nDune,Herbert\n"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
