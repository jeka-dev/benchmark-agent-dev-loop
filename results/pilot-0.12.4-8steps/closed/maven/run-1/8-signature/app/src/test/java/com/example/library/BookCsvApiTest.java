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
import com.example.library.loan.LoanService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
    void exportsBooksWithAvailability() throws Exception {
        long dune = givenBook("Dune", "Frank Herbert");
        long miserables = givenBook("Les Misérables 書", "Victor Hugo");
        loanService.borrowBook(dune, "Alice");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,false\r\n"
                + miserables + ",Les Misérables 書,Victor Hugo,true\r\n");
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long id = givenBook("The \"Best\" Of", "Herbert, Frank");
        long multiline = givenBook("Two\nlines", "A");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + id + ",\"The \"\"Best\"\" Of\",\"Herbert, Frank\",true\r\n"
                + multiline + ",\"Two\nlines\",A,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables 書,Victor Hugo
                "The ""Best"" Of","Herbert, Frank"
                "Two
                lines",A
                """)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}", JsonCompareMode.STRICT));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables 書", "Victor Hugo", true),
                        tuple("The \"Best\" Of", "Herbert, Frank", true),
                        tuple("Two\nlines", "A", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "\uFEFFtitle,author\nDune,Frank Herbert\n"
    })
    void acceptsUsualCsvVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Dune");
    }

    @Test
    void importHonoursDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nLes Misérables,Victor Hugo\n".getBytes(ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 0}", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n  ,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            // no author at all
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void missingOrBlankValueIsUnprocessableAndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // too many values
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            // malformed quoting
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n",
            // missing or wrong header
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n"
    })
    void rejectsInvalidCsvAndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitleAndImportsNothing() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",A\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsBodyThatIsNotUtf8() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv")
                        .content("title,author\nLes Misérables,Victor Hugo\n".getBytes(ISO_8859_1)))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOtherContentTypes() throws Exception {
        mvc.perform(post("/books/import").contentType("application/json").content("{}"))
                .andExpect(status().isUnsupportedMediaType());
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

    private long givenBook(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }
}
