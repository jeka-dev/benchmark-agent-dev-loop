package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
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
        assertThat(export()).isEqualTo("id,title,author,available\n");
    }

    @Test
    void exportsBooksQuotingSpecialCharacters() throws Exception {
        Book plain = books.save(new Book("Les Misérables 日本", "Victor Hugo"));
        Book comma = new Book("Eats, Shoots", "Say \"hi\"");
        comma.setAvailable(false);
        comma = books.save(comma);
        Book lineBreak = books.save(new Book("Two\nlines", "Someone"));

        assertThat(export()).isEqualTo("id,title,author,available\n"
                + plain.getId() + ",Les Misérables 日本,Victor Hugo,true\n"
                + comma.getId() + ",\"Eats, Shoots\",\"Say \"\"hi\"\"\",false\n"
                + lineBreak.getId() + ",\"Two\nlines\",Someone,true\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\nLes Misérables,Victor Hugo\r\n\"Eats, \"\"Shoots\"\"\",\"Two\nlines\"\r\n")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"imported\": 2}"));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Les Misérables"))
                .andExpect(jsonPath("$[0].author").value("Victor Hugo"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Eats, \"Shoots\""))
                .andExpect(jsonPath("$[1].author").value("Two\nlines"));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void ignoresByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n").andExpect(status().isCreated());
    }

    @Test
    void honoursDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());
        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Émile");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "Dune,Frank Herbert\n",
        "author,title\nFrank Herbert,Dune\n",
        "title,author\nDune,Frank Herbert\nEmma,Jane,Austen\n",
        "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
        "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n"
    })
    void rejectsInvalidCsvWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Frank Herbert\n,Jane Austen\n",
        "title,author\nDune,Frank Herbert\nEmma,\n",
        "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
        "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsMissingOrBlankValueWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitleWithoutImportingAnything() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(1001) + ",A\n")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedUtf8() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv")
                        .content("title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());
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
