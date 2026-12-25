package com.example.library;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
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
        long comma = books.save(new Book("Eats, Shoots", "Zoë")).getId();
        long quote = books.save(new Book("The \"Best\"", "東野")).getId();
        Book borrowed = new Book("Two\nlines", "Ann");
        borrowed.setAvailable(false);
        long lineBreak = books.save(borrowed).getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots\",Zoë,true\r\n"
                + quote + ",\"The \"\"Best\"\"\",東野,true\r\n"
                + lineBreak + ",\"Two\nlines\",Ann,false\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String eol) throws Exception {
        String csv = String.join(eol,
                "title,author", "\"Eats, Shoots\",Zoë", "\"The \"\"Best\"\"\",東野", "\"Two\nlines\",Ann", "");

        importCsv(csv.getBytes(UTF_8), "text/csv")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(3));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Eats, Shoots", "Zoë", true),
                        tuple("The \"Best\"", "東野", true),
                        tuple("Two\nlines", "Ann", true));
    }

    @Test
    void importsHeaderOnlyFileAsZeroBooks() throws Exception {
        importCsv("title,author\n".getBytes(UTF_8), "text/csv")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void importsFileStartingWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Herbert".getBytes(UTF_8), "text/csv")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void honoursDeclaredCharset() throws Exception {
        importCsv("title,author\nEmma,Zoë".getBytes(ISO_8859_1), "text/csv;charset=ISO-8859-1")
                .andExpect(status().isCreated());
        assertThat(books.findAll()).extracting(Book::getAuthor).containsExactly("Zoë");
    }

    @Test
    void rejectsContentThatIsNotUtf8() throws Exception {
        importCsv("title,author\nEmma,Zoë".getBytes(ISO_8859_1), "text/csv").andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n"
    })
    void importsNothingWhenFileIsMalformed(String csv) throws Exception {
        importCsv(csv.getBytes(UTF_8), "text/csv").andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n,Austen\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\n\"  \",Austen\n",
            "title,author\nDune,Herbert\nEmma\n"
    })
    void importsNothingWhenAValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv.getBytes(UTF_8), "text/csv").andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenAValueIsTooLong() throws Exception {
        String csv = "title,author\nDune,Herbert\n" + "x".repeat(256) + ",Austen\n";
        importCsv(csv.getBytes(UTF_8), "text/csv").andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, UTF_8);
    }

    private ResultActions importCsv(byte[] body, String contentType) throws Exception {
        return mvc.perform(post("/books/import").contentType(contentType).content(body));
    }
}
