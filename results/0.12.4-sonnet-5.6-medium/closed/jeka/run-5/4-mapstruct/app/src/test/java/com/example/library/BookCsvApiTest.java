package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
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
        Long first = books.save(new Book("Les Misérables, tome 1", "Victor \"V.\" Hugo")).getId();
        Book lent = new Book("Two\nlines", "Émile Zola");
        lent.lend();
        Long second = books.save(lent).getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + first + ",\"Les Misérables, tome 1\",\"Victor \"\"V.\"\" Hugo\",true\r\n"
                + second + ",\"Two\nlines\",Émile Zola,false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\n\"Les Misérables, tome 1\",\"Victor \"\"V.\"\" Hugo\"\r\n\"Two\nlines\",Émile Zola\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Les Misérables, tome 1", "Victor \"V.\" Hugo", true),
                        org.assertj.core.groups.Tuple.tuple("Two\nlines", "Émile Zola", true));
    }

    @Test
    void ignoresByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromAHeaderAlone() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void importsNothingFromAnInvalidDocument(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n ,Someone\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\nEmma\n",
            "title,author\nDune,Frank Herbert\n,\n"
    })
    void importsNothingIfAValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingIfAValueIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "a".repeat(256) + ",x\n")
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
        // No charset in the content type: the body must be read as UTF-8
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
