package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

    @Autowired
    private LibraryService library;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exportsOnlyHeaderWithoutBooks() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = library.addBook("Dune", "Frank Herbert").getId();
        long miserables = library.addBook("Les Misérables 悲惨世界", "Victor Hugo").getId();
        library.borrowBook(miserables, "Alice");

        assertThat(export()).isEqualTo(
                "id,title,author,available\r\n"
                        + dune + ",Dune,Frank Herbert,true\r\n"
                        + miserables + ",Les Misérables 悲惨世界,Victor Hugo,false\r\n");
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long id = library.addBook("The \"Best\"\nof", "Herbert, Frank").getId();

        assertThat(export()).isEqualTo(
                "id,title,author,available\r\n"
                        + id + ",\"The \"\"Best\"\"\nof\",\"Herbert, Frank\",true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String lineBreak) throws Exception {
        importCsv(String.join(lineBreak,
                "title,author",
                "Les Misérables 悲惨世界,Victor Hugo",
                "\"The \"\"Best\"\"\nof\",\"Herbert, Frank\""))
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 2}", JsonCompareMode.STRICT));

        assertThat(library.listBooks())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Les Misérables 悲惨世界", "Victor Hugo", true),
                        tuple("The \"Best\"\nof", "Herbert, Frank", true));
    }

    @Test
    void importAcceptsByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n").andExpect(status().isCreated());

        assertThat(books.count()).isEqualTo(1);
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 0}", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            ",Jane Austen",
            "Emma,",
            "  ,Jane Austen",
            "Emma,\"  \"",
            ",",
            "Emma"
    })
    void importsNothingIfAnyLineMissesAValue(String line) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + line).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Emma,Jane Austen,extra", "\"Emma,Jane Austen"})
    void importsNothingIfAnyLineIsMalformed(String line) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + line).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingIfAnyTitleIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Jane Austen")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\n", "Dune,Frank Herbert", "author,title\nFrank Herbert,Dune", "title\nDune"})
    void importRequiresHeader(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    /** Sends UTF-8 without declaring it, as most clients do. */
    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType(MediaType.valueOf("text/csv"))
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
