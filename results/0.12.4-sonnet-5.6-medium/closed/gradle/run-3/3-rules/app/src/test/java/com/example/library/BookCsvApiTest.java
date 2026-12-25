package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import org.apache.commons.csv.CSVFormat;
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
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void exportQuotesSpecialValuesAndKeepsUnicode() throws Exception {
        Book first = books.save(new Book("Dune, \"Messiah\"", "Line\nBreak"));
        Book second = books.save(new Book("Cien años de soledad", "García Márquez"));

        String csv = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(csv).isEqualTo("id,title,author,available\r\n"
                + first.getId() + ",\"Dune, \"\"Messiah\"\"\",\"Line\nBreak\",true\r\n"
                + second.getId() + ",Cien años de soledad,García Márquez,true\r\n");
        assertThat(CSVFormat.RFC4180.parse(new StringReader(csv)).getRecords()).hasSize(3);
    }

    @Test
    void importsQuotedAndUnicodeValues() throws Exception {
        importCsv("title,author\r\n\"Dune, \"\"Messiah\"\"\",\"Line\nBreak\"\r\nCien años,García\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Dune, \"Messiah\"", "Line\nBreak", true),
                        tuple("Cien años", "García", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"title,author\nDune,Herbert", "\uFEFFtitle,author\r\nDune,Herbert\r\n"})
    void acceptsLineFeedsByteOrderMarkAndMissingFinalNewline(String csv) throws Exception {
        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromAHeaderOnlyFile() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "title,author\nDune,Herbert\n ,Herbert\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\n\nEmma,Austen\n",
            "title,author\nDune,Herbert\nEmma\n"
    })
    void rejectsMissingValuesWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n"
    })
    void rejectsInvalidFilesWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        byte[] latin1 = "title,author\nCien años,García\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
