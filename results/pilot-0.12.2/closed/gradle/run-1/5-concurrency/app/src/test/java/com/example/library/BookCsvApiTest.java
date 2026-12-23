package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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

    // --- export ---

    @Test
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsOneLinePerBook() throws Exception {
        long dune = givenBook("Dune", "Frank Herbert");
        Book onLoan = new Book("Les Misérables", "Victor Hugo");
        onLoan.setAvailable(false);
        long miserables = books.save(onLoan).getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + miserables + ",Les Misérables,Victor Hugo,false\r\n");
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long id = givenBook("One, \"Two\"", "Line 1\nLine 2");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + id + ",\"One, \"\"Two\"\"\",\"Line 1\nLine 2\",true\r\n");
    }

    // --- import ---

    @Test
    void importsBooks() throws Exception {
        expectImported("title,author\nDune,Frank Herbert\nLes Misérables,Victor Hugo\n", 2);

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Les Misérables", "Victor Hugo", true));
    }

    @Test
    void importsQuotedValuesAndWindowsLineEndings() throws Exception {
        expectImported("title,author\r\n\"One, \"\"Two\"\"\",\"Line 1\nLine 2\"\r\n", 1);

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor)
                .containsExactly(tuple("One, \"Two\"", "Line 1\nLine 2"));
    }

    @Test
    void importsFileStartingWithByteOrderMark() throws Exception {
        expectImported("\uFEFFtitle,author\nDune,Frank Herbert", 1);
    }

    @Test
    void importHonoursDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType(new MediaType("text", "csv", StandardCharsets.ISO_8859_1))
                        .content("title,author\nLes Misérables,Victor Hugo".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        expectImported("title,author\n", 0);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsWholeImportWhenAValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv.getBytes(StandardCharsets.UTF_8)).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void rejectsMalformedImportAsAWhole(String csv) throws Exception {
        importCsv(csv.getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportWithTooLongTitle() throws Exception {
        String csv = "title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n";

        importCsv(csv.getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotValidUtf8() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    // --- helpers ---

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(byte[] csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv));
    }

    private void expectImported(String csv, int count) throws Exception {
        importCsv(csv.getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": " + count + "}", JsonCompareMode.STRICT));
        assertThat(books.count()).isEqualTo(count);
    }

    private long givenBook(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }
}
