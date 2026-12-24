package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class BookCsvApiTest {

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
    void exportsOnlyHeaderWhenLibraryIsEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = books.save(new Book("Dune", "Frank Herbert")).getId();
        Book borrowed = new Book("Les Misérables 本", "Victor Hugo");
        borrowed.borrow();
        long miserables = books.save(borrowed).getId();

        assertThat(export()).isEqualTo("""
                id,title,author,available
                %d,Dune,Frank Herbert,true
                %d,Les Misérables 本,Victor Hugo,false
                """.formatted(dune, miserables).replace("\n", "\r\n"));
    }

    @Test
    void quotesSpecialCharactersInExport() throws Exception {
        long id = books.save(new Book("The \"Best\"\nof", "Herbert, Frank")).getId();

        assertThat(export()).isEqualTo(
                "id,title,author,available\r\n" + id + ",\"The \"\"Best\"\"\nof\",\"Herbert, Frank\",true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        expectImported(importCsv("""
                title,author
                Les Misérables 本,Victor Hugo
                "The ""Best""
                of","Herbert, Frank"
                """), 2);

        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables 本", "Victor Hugo", true),
                        tuple("The \"Best\"\nof", "Herbert, Frank", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "title,author\nDune,Frank Herbert\n\n",
            "\uFEFFtitle,author\nDune,Frank Herbert\n"})
    void acceptsUsualFileVariants(String csv) throws Exception {
        expectImported(importCsv(csv), 1);

        assertThat(books.findAll()).extracting(Book::getAuthor).containsExactly("Frank Herbert");
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        expectImported(importCsv("title,author\n"), 0);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n  ,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\nEmma,\" \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n"})
    void importsNothingWhenAnyValueIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "author,title\nFrank Herbert,Dune\n",
            "Dune,Frank Herbert\n",
            ""})
    void importsNothingWhenCsvIsInvalid(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportOfTooLongTitle() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",y\n").andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportNotInUtf8() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportOfOtherContentType() throws Exception {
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

    private static void expectImported(ResultActions result, int count) throws Exception {
        result.andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": %d}".formatted(count), JsonCompareMode.STRICT));
    }
}
