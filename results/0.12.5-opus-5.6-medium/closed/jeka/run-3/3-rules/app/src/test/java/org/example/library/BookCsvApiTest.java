package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.Charset;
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
    void exportsBooksQuotingSpecialCharacters() throws Exception {
        long plain = givenBook("Les Misérables 本", "Victor Hugo");
        long comma = givenBook("Dune, part 1", "Frank \"F\" Herbert");
        long lineBreak = givenBook("Two\nlines", "Anonymous");
        mvc.perform(post("/books/{id}/loans", plain).contentType(MediaType.APPLICATION_JSON)
                .content("{\"borrower\": \"Alice\"}")).andExpect(status().isCreated());

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain + ",Les Misérables 本,Victor Hugo,false\r\n"
                + comma + ",\"Dune, part 1\",\"Frank \"\"F\"\" Herbert\",true\r\n"
                + lineBreak + ",\"Two\nlines\",Anonymous,true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String eol) throws Exception {
        String csv = String.join(eol, "title,author", "Les Misérables 本,Victor Hugo",
                "\"Dune, part 1\",\"Frank \"\"F\"\" Herbert\"", "\"Two\nlines\",Anonymous", "");

        importCsv(csv, StandardCharsets.UTF_8, "text/csv").andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}", JsonCompareMode.STRICT));

        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables 本", "Victor Hugo", true),
                        tuple("Dune, part 1", "Frank \"F\" Herbert", true),
                        tuple("Two\nlines", "Anonymous", true));
    }

    @Test
    void importsHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 0}", JsonCompareMode.STRICT));
    }

    @Test
    void importsFileWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Herbert\n").andExpect(status().isCreated());

        assertThat(books.count()).isEqualTo(1);
    }

    @Test
    void importHonorsDeclaredCharset() throws Exception {
        importCsv("title,author\nÉté,Zoé\n", StandardCharsets.ISO_8859_1, "text/csv;charset=ISO-8859-1")
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Été");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nDune,Herbert,1965\n",
            "title,author\nDune,Herbert\n\"Dune,Herbert\n",
            "title,author\nDune,Herbert\n\"Dune\"x,Herbert\n"})
    void importsNothingWhenMalformed(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n ,Herbert\n",
            "title,author\nDune,Herbert\nDune,\n",
            "title,author\nDune,Herbert\n\"\",Herbert\n",
            "title,author\nDune,Herbert\nDune\n"})
    void importsNothingWhenValueIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void importRejectsTooLongTitle() throws Exception {
        importCsv("title,author\nDune,Herbert\n" + "x".repeat(256) + ",Herbert\n")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Record 3: title size must be between 0 and 255"));

        assertThat(books.count()).isZero();
    }

    @Test
    void importRejectsInvalidUtf8() throws Exception {
        importCsv("title,author\nÉté,Zoé\n", StandardCharsets.ISO_8859_1, "text/csv")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    private long givenBook(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export")).andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return importCsv(csv, StandardCharsets.UTF_8, "text/csv");
    }

    private ResultActions importCsv(String csv, Charset charset, String contentType) throws Exception {
        return mvc.perform(post("/books/import").header("Content-Type", contentType).content(csv.getBytes(charset)));
    }
}
