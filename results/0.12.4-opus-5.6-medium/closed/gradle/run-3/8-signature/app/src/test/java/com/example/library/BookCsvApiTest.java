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
    void exportsBooksWithQuotingAndUtf8() throws Exception {
        long plain = books.save(new Book("Les Misérables", "Victor Hugo")).getId();
        long comma = books.save(new Book("Eats, Shoots", "Lynne \"LT\" Truss")).getId();
        Book borrowed = new Book("Two\nlines", "東野 圭吾");
        borrowed.setAvailable(false);
        long multiline = books.save(borrowed).getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain + ",Les Misérables,Victor Hugo,true\r\n"
                + comma + ",\"Eats, Shoots\",\"Lynne \"\"LT\"\" Truss\",true\r\n"
                + multiline + ",\"Two\nlines\",東野 圭吾,false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables,Victor Hugo
                "Eats, Shoots","Lynne ""LT"" Truss"
                "Two
                lines",東野 圭吾
                """)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}"));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("Eats, Shoots", "Lynne \"LT\" Truss", true),
                        tuple("Two\nlines", "東野 圭吾", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "\uFEFFtitle,author\nDune,Frank Herbert\n"
    })
    void acceptsCommonFileVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Dune");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Nobody\n",
            "title,author\nDune,Frank Herbert\nEmma,  \n",
            "title,author\nDune,Frank Herbert\n\"\",Nobody\nEmma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void missingValueImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "author,title\nFrank Herbert,Dune\n",
            "Dune,Frank Herbert\n",
            ""
    })
    void invalidCsvImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void tooLongTitleImportsNothing() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",A\n")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void malformedUtf8ImportsNothing() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1), "text/csv")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void honoursDeclaredCharset() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1),
                "text/csv;charset=ISO-8859-1")
                .andExpect(status().isCreated());
        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return importCsv(csv.getBytes(StandardCharsets.UTF_8), "text/csv");
    }

    private ResultActions importCsv(byte[] csv, String contentType) throws Exception {
        return mvc.perform(post("/books/import").contentType(MediaType.parseMediaType(contentType)).content(csv));
    }
}
