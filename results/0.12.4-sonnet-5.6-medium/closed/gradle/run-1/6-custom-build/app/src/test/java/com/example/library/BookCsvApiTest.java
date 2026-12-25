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

    private ResultActions importCsv(byte[] body) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(body));
    }

    private ResultActions importCsv(String body) throws Exception {
        return importCsv(body.getBytes(UTF_8));
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(UTF_8);
    }

    @Test
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksWithQuotingAndAvailability() throws Exception {
        Book first = books.save(new Book("Emma, \"a novel\"", "Jane\nAusten"));
        Book second = new Book("Été", "Camus");
        second.markBorrowed();
        second = books.save(second);

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + first.getId() + ",\"Emma, \"\"a novel\"\"\",\"Jane\nAusten\",true\r\n"
                + second.getId() + ",Été,Camus,false\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String eol) throws Exception {
        importCsv(String.join(eol, "title,author", "\"Emma, \"\"a novel\"\"\",Austen", "Été,Camus", ""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("Emma, \"a novel\"", "Austen", true),
                        org.assertj.core.groups.Tuple.tuple("Été", "Camus", true));
    }

    @Test
    void importsQuotedLineBreaksAndByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\n\"Two\nLines\",A").andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Two\nLines");
    }

    @Test
    void importingOnlyTheHeaderImportsNothing() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n"
    })
    void rejectsBadFilesWithoutImportingAnything(String body) throws Exception {
        importCsv(body).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n ,Austen\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\n\nEmma,Austen\n",
            "title,author\nDune,Herbert\nEmma\n"
    })
    void rejectsMissingOrBlankValuesWithoutImportingAnything(String body) throws Exception {
        importCsv(body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongValues() throws Exception {
        importCsv("title,author\nDune,Herbert\n" + "x".repeat(256) + ",A\n").andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsBodiesThatAreNotUtf8() throws Exception {
        importCsv("title,author\nÉté,Camus\n".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }
}
