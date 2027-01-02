package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.assertj.core.groups.Tuple;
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
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksWithQuotingAndUtf8() throws Exception {
        Book plain = books.save(new Book("Dune", "Frank Herbert"));
        Book awkward = new Book("Say \"hi\",\nthen leave", "Gabriel García Márquez");
        awkward.lend();
        books.save(awkward);

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain.getId() + ",Dune,Frank Herbert,true\r\n"
                + awkward.getId() + ",\"Say \"\"hi\"\",\nthen leave\",Gabriel García Márquez,false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\nDune,Frank Herbert\r\n\"Say \"\"hi\"\",\nthen leave\",García\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        Tuple.tuple("Dune", "Frank Herbert", true),
                        Tuple.tuple("Say \"hi\",\nthen leave", "García", true));
        List<CSVRecord> exported = CSVFormat.DEFAULT.parse(new StringReader(export())).getRecords();
        assertThat(exported).hasSize(3);
    }

    @Test
    void acceptsByteOrderMarkLfEndingsAndCharsetParameter() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv;charset=UTF-8")
                        .content("\uFEFFtitle,author\nDune,Frank Herbert".getBytes(StandardCharsets.UTF_8)))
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
        "\n\n",
        "title,author\nDune,Frank Herbert\n,Nobody\n",
        "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
        "title,author\nDune,Frank Herbert\nEmma\n",
        "title,author\nEmma,Jane Austen,extra\n,Nobody\n"
    })
    void rejectsMissingValuesWithoutImportingAnything(String file) throws Exception {
        importCsv(file).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Dune,Frank Herbert\n",
        "author,title\nFrank Herbert,Dune\n",
        "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
        "title,author\nDune,Frank Herbert\n\"unclosed,Jane Austen\n"
    })
    void rejectsBadFileWithoutImportingAnything(String file) throws Exception {
        importCsv(file).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv")
                        .content("title,author\nDune,García".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    private ResultActions importCsv(String file) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(file.getBytes(StandardCharsets.UTF_8)));
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
