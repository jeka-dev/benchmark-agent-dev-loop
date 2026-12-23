package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.example.library.book.Book;
import org.example.library.book.BookRepository;
import org.example.library.loan.LoanRepository;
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

    private static final String TRICKY_TITLE = "Say \"hi\", then\nleave";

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
    void exportsOnlyHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooks() throws Exception {
        long first = books.save(new Book("Les Misérables", "Hugo, Victor")).getId();
        long second = books.save(new Book(TRICKY_TITLE, "村上春樹")).getId();
        mvc.perform(post("/books/{id}/loans", first)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"borrower\": \"Alice\"}"))
                .andExpect(status().isCreated());

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + first + ",Les Misérables,\"Hugo, Victor\",false\r\n"
                + second + ",\"Say \"\"hi\"\", then\nleave\",村上春樹,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\nLes Misérables,\"Hugo, Victor\"\n\"Say \"\"hi\"\", then\nleave\",村上春樹\n")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"imported\": 2}"));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Les Misérables", "Hugo, Victor", true),
                        tuple(TRICKY_TITLE, "村上春樹", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "title,author\n\nDune,Frank Herbert\n\n",
            "\uFEFFtitle,author\nDune,Frank Herbert\n"})
    void acceptsUsualCsvVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor)
                .containsExactly(tuple("Dune", "Frank Herbert"));
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,   \n",
            "title,author\nDune,Frank Herbert\nEmma\n"})
    void importsNothingWhenAValueIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            ""})
    void importsNothingWhenMalformed(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenAValueIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void honorsCharsetOfTheRequest() throws Exception {
        byte[] body = "title,author\nLes Misérables,Hugo\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(body)).andExpect(status().isBadRequest());
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1").content(body))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    @Test
    void rejectsImportOfAnotherContentType() throws Exception {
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
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
