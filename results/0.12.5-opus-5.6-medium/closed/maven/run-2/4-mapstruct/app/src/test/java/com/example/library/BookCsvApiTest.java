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
    void exportsOnlyTheHeaderWhenThereAreNoBooks() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsOneLinePerBook() throws Exception {
        long dune = save("Dune", "Frank Herbert");
        long miserables = save("Les Misérables", "Victor Hugo");
        loanService.borrowBook(dune, "Alice");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,false\r\n"
                + miserables + ",Les Misérables,Victor Hugo,true\r\n");
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long id = save("The \"Best\" Book", "Herbert, Frank");
        long multiline = save("Two\nlines", "Anonymous");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + id + ",\"The \"\"Best\"\" Book\",\"Herbert, Frank\",true\r\n"
                + multiline + ",\"Two\nlines\",Anonymous,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables,Victor Hugo
                "The ""Best"" Book","Herbert, Frank"
                "Two
                lines",Anonymous
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(3));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("The \"Best\" Book", "Herbert, Frank", true),
                        tuple("Two\nlines", "Anonymous", true));
    }

    @Test
    void importAcceptsWindowsLineEndingsAndByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\r\nDune,Frank Herbert\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importHonoursTheDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import")
                        .header("Content-Type", "text/csv;charset=ISO-8859-1")
                        .content("title,author\nLes Misérables,Victor Hugo\n".getBytes(ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Frank Herbert\n,Jane Austen\n",
        "title,author\nDune,Frank Herbert\nEmma,\n",
        "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
        "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenAnyLineHasAMissingOrBlankValue(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
        "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
        "author,title\nFrank Herbert,Dune\n",
        "Dune,Frank Herbert\n",
        ""
    })
    void importsNothingWhenTheFileIsMalformed(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importRejectsValueTooLongToStore() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Anonymous\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importReportsBlankValueOverTooLongValue() throws Exception {
        importCsv("title,author\n" + "x".repeat(256) + ",\n").andExpect(status().isUnprocessableContent());
    }

    @Test
    void importRejectsMalformedUtf8() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n".getBytes(ISO_8859_1))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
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
        return mvc.perform(post("/books/import").header("Content-Type", "text/csv").content(csv));
    }
}
