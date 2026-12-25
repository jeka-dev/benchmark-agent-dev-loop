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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class BookCsvApiTests {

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
    void exportsOnlyTheHeaderWithoutBooks() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksQuotingSpecialCharacters() throws Exception {
        Book plain = books.save(new Book("Les Misérables", "Victor Hugo"));
        Book comma = new Book("Dune", "Herbert, Frank");
        comma.setAvailable(false);
        comma = books.save(comma);
        Book quote = books.save(new Book("The \"Best\" Book", "Two\nLines"));

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain.getId() + ",Les Misérables,Victor Hugo,true\r\n"
                + comma.getId() + ",Dune,\"Herbert, Frank\",false\r\n"
                + quote.getId() + ",\"The \"\"Best\"\" Book\",\"Two\nLines\",true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n\"The \"\"Best\"\" Book\",\"Two,\nLines\"\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 2}"));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("The \"Best\" Book", "Two,\nLines", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"title,author", "title,author\r\n"})
    void importsNothingFromHeaderOnly(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void acceptsByteOrderMarkAndWindowsLineEndings() throws Exception {
        importCsv("\uFEFFtitle,author\r\nDune,Frank Herbert\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void rejectsMalformedCsvWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Someone\n",
            "title,author\nDune,Frank Herbert\nEmma,  \n",
            "title,author\nDune,Frank Herbert\nEmma,\"\"\n",
            "title,author\nDune,Frank Herbert\nEmma\n",
            "title,author\nDune,Frank Herbert\n,\n"
    })
    void rejectsMissingOrBlankValueWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongValueWithoutImportingAnything() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType(MediaType.parseMediaType("text/csv"))
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
