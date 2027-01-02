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
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksQuotingSpecialCharacters() throws Exception {
        long plain = books.save(new Book("Les Misérables 本", "Victor Hugo")).getId();
        long comma = books.save(new Book("Eats, Shoots", "Lynne Truss")).getId();
        long quote = books.save(new Book("The \"Best\" Book", "Line\nBreak")).getId();
        Book borrowed = new Book("Dune", "Frank Herbert");
        borrowed.setAvailable(false);
        long onLoan = books.save(borrowed).getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain + ",Les Misérables 本,Victor Hugo,true\r\n"
                + comma + ",\"Eats, Shoots\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Book\",\"Line\nBreak\",true\r\n"
                + onLoan + ",Dune,Frank Herbert,false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\n"
                + "Les Misérables 本,Victor Hugo\n"
                + "\"Eats, Shoots\",Lynne Truss\r\n"
                + "\"The \"\"Best\"\" Book\",\"Line\nBreak\"")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}"));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables 本", "Victor Hugo", true),
                        tuple("Eats, Shoots", "Lynne Truss", true),
                        tuple("The \"Best\" Book", "Line\nBreak", true));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void acceptsByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "Dune,Frank Herbert\n",
        "author,title\nFrank Herbert,Dune\n",
        "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
        "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
        "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n"
    })
    void importsNothingWhenCsvIsInvalid(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Frank Herbert\n,Jane Austen\n",
        "title,author\nDune,Frank Herbert\nEmma,\n",
        "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
        "title,author\nDune,Frank Herbert\nEmma,   \n",
        "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenAnyValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",A\n")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOtherContentTypes() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return importCsv(csv.getBytes(StandardCharsets.UTF_8));
    }

    private ResultActions importCsv(byte[] csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv));
    }
}
