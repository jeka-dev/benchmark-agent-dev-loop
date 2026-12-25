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

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.example.library.loan.LoanService;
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

    @Autowired
    private LoanService loanService;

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
    void exportsBooksQuotingSpecialValues() throws Exception {
        long plain = save("Les Misérables", "Victor Hugo");
        long comma = save("Dune", "Herbert, Frank");
        long quote = save("The \"Best\" Book", "A");
        long lineBreak = save("Two\nlines", "B");
        loanService.borrow(comma, "Alice");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain + ",Les Misérables,Victor Hugo,true\r\n"
                + comma + ",Dune,\"Herbert, Frank\",false\r\n"
                + quote + ",\"The \"\"Best\"\" Book\",A,true\r\n"
                + lineBreak + ",\"Two\nlines\",B,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\r\n"
                + "\"The \"\"Best\"\", Book\",\"Two\nlines\"\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 2}"));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("The \"Best\", Book", "Two\nlines", true));
    }

    @Test
    void importsHeaderOnlyAsZeroBooks() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void importAcceptsByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Herbert").andExpect(status().isCreated());
        assertThat(books.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Herbert\n,Austen\n",
        "title,author\nDune,Herbert\nEmma,\n",
        "title,author\nDune,Herbert\n\"  \",Austen\n",
        "title,author\nDune,Herbert\nEmma,  \n",
        "title,author\nDune,Herbert\nEmma\n"
    })
    void rejectsImportWithMissingValueWithoutSavingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().is(422));
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Herbert\nEmma,Austen,extra\n",
        "title,author\nDune,Herbert\n\"Emma,Austen\n",
        "author,title\nHerbert,Dune\n",
        "Dune,Herbert\n",
        "\n"
    })
    void rejectsMalformedImportWithoutSavingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongValueWithoutSavingAnything() throws Exception {
        importCsv("title,author\nDune,Herbert\n" + "x".repeat(256) + ",A\n").andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotUtf8() throws Exception {
        importCsv("title,author\nLes Misérables,Hugo\n".getBytes(ISO_8859_1)).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotCsv() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private long save(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return importCsv(csv.getBytes(UTF_8));
    }

    private ResultActions importCsv(byte[] csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv));
    }
}
