package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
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
    LibraryService library;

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
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksWithQuotingAndUtf8() throws Exception {
        Book plain = library.addBook("Émile", "Rousseau");
        Book special = library.addBook("One, \"Two\"\nThree", "Doe, Jane");
        library.borrow(special.getId(), "Ann");

        String csv = export();

        assertThat(csv)
                .startsWith("id,title,author,available\r\n")
                .contains(plain.getId() + ",Émile,Rousseau,true\r\n")
                .contains(special.getId() + ",\"One, \"\"Two\"\"\nThree\",\"Doe, Jane\",false\r\n");
        List<CSVRecord> records = CSVFormat.RFC4180.parse(new StringReader(csv)).getRecords();
        assertThat(records).hasSize(3);
        assertThat(records.get(2).get(1)).isEqualTo("One, \"Two\"\nThree");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\nÉmile,Rousseau\r\n\"One, \"\"Two\"\"\nThree\",\"Doe, Jane\"\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Émile"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("One, \"Two\"\nThree"))
                .andExpect(jsonPath("$[1].author").value("Doe, Jane"));
    }

    @Test
    void acceptsByteOrderMarkAndLineFeeds() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Herbert")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void honoursDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nÉmile,Rousseau".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());
        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Émile");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n"
    })
    void rejectsInvalidFileWithoutImportingAnything(String body) throws Exception {
        importCsv(body).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n,Herbert\n",
            "title,author\nDune,Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Herbert\n\nEmma,Austen\n",
            "title,author\nDune,Herbert\nEmma\n"
    })
    void rejectsMissingOrBlankValuesWithoutImportingAnything(String body) throws Exception {
        importCsv(body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongAndWronglyEncodedValues() throws Exception {
        importCsv("title,author\nDune,Herbert\n" + "x".repeat(256) + ",a\n").andExpect(status().isBadRequest());
        mvc.perform(post("/books/import").contentType("text/csv")
                        .content("title,author\nÉmile,Rousseau".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private ResultActions importCsv(String body) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(body.getBytes(StandardCharsets.UTF_8)));
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
