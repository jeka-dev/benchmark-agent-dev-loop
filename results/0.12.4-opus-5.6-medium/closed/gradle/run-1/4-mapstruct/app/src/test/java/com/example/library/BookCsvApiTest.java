package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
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
    void exportsBooksQuotingSpecialValues() throws Exception {
        long plain = books.save(new Book("Les Misérables", "Victor Hugo")).getId();
        long comma = books.save(new Book("Eats, Shoots", "Lynne Truss")).getId();
        long quote = books.save(new Book("The \"Best\"", "Line\nBreak")).getId();
        Book onLoan = new Book("Dune", "Frank Herbert");
        onLoan.setAvailable(false);
        long borrowed = books.save(onLoan).getId();

        assertThat(export()).isEqualTo(String.join("\r\n",
                "id,title,author,available",
                plain + ",Les Misérables,Victor Hugo,true",
                comma + ",\"Eats, Shoots\",Lynne Truss,true",
                quote + ",\"The \"\"Best\"\"\",\"Line\nBreak\",true",
                borrowed + ",Dune,Frank Herbert,false",
                ""));
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n\"Eats, \"\"Shoots\"\"\",\"Line\nBreak\"\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 2}"));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("Eats, \"Shoots\"", "Line\nBreak", true));
    }

    @Test
    void importsWindowsFileWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\r\nDune,Frank Herbert\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsUsingTheDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nÉmile,Rousseau".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Émile");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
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
    void rejectsInvalidFileWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {",Nobody", "Emma,  ", "Emma,", "Emma", "\"\",\"\""})
    void rejectsMissingValueWithoutImportingAnything(String line) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + line + "\n")
                .andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitleWithoutImportingAnything() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv")
                        .content("title,author\nÉmile,Rousseau".getBytes(StandardCharsets.ISO_8859_1)))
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
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
