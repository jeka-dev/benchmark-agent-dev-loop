package com.example.library;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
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
    void exportsBooksQuotingSpecialCharacters() throws Exception {
        long plain = books.save(new Book("Les Misérables", "Victor Hugo")).getId();
        long comma = books.save(new Book("Eats, Shoots", "Truss")).getId();
        long quote = books.save(new Book("The \"Best\"", "Two\nLines")).getId();
        mvc.perform(post("/books/{id}/loans", comma)
                .contentType(MediaType.APPLICATION_JSON).content("{\"borrower\": \"Alice\"}"))
                .andExpect(status().isCreated());

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain + ",Les Misérables,Victor Hugo,true\r\n"
                + comma + ",\"Eats, Shoots\",Truss,false\r\n"
                + quote + ",\"The \"\"Best\"\"\",\"Two\nLines\",true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\nLes Misérables,Victor Hugo\r\n\"Eats, \"\"Shoots\"\"\",\"Two\nLines\"\r\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 2}", JsonCompareMode.STRICT));

        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("Eats, \"Shoots\"", "Two\nLines", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Herbert",
        "\uFEFFtitle,author\nDune,Herbert\n",
        "title,author\n\nDune,Herbert\n\n"
    })
    void toleratesByteOrderMarkAndEmptyLines(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 1}", JsonCompareMode.STRICT));
        assertThat(books.count()).isOne();
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 0}", JsonCompareMode.STRICT));
    }

    @Test
    void honoursDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1")
                .content("title,author\nÉté,Zoé\n".getBytes(ISO_8859_1)))
                .andExpect(status().isCreated());
        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Été");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Herbert\n,Nobody\n",
        "title,author\nDune,Herbert\nUntitled,  \n",
        "title,author\nDune,Herbert\nEmma,\"\"\n",
        "title,author\nDune,Herbert\nEmma\n"
    })
    void importsNothingWhenAnyValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Herbert\nEmma,Austen,extra\n",
        "title,author\nDune,Herbert\n\"Emma,Austen\n",
        "author,title\nHerbert,Dune\n",
        "Dune,Herbert\n",
        ""
    })
    void importsNothingFromMalformedFile(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        importCsv("title,author\nDune,Herbert\n" + "x".repeat(256) + ",A\n").andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsBytesThatAreNotUtf8() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv")
                .content("title,author\nÉté,Zoé\n".getBytes(ISO_8859_1)))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(UTF_8)));
    }
}
