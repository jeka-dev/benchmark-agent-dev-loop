package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class BookCsvApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private LibraryService library;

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
    void exportsBooks() throws Exception {
        long dune = library.addBook("Dune", "Frank Herbert").getId();
        long miserables = library.addBook("Les Misérables", "Victor Hugo").getId();
        library.borrowBook(miserables, "Alice");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + miserables + ",Les Misérables,Victor Hugo,false\r\n");
    }

    @Test
    void quotesSpecialCharactersInExport() throws Exception {
        long id = library.addBook("The \"Best\"\nof", "Doe, Jane").getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + id + ",\"The \"\"Best\"\"\nof\",\"Doe, Jane\",true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\nLes Misérables,Victor Hugo\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(library.listBooks()).extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Les Misérables", "Victor Hugo", true));
    }

    @Test
    void importsQuotedValues() throws Exception {
        importCsv("title,author\r\n\"The \"\"Best\"\"\nof\",\"Doe, Jane\"\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));

        Book book = library.listBooks().getFirst();
        assertThat(book.getTitle()).isEqualTo("The \"Best\"\nof");
        assertThat(book.getAuthor()).isEqualTo("Doe, Jane");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void importsFileWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert").andExpect(status().isCreated());

        assertThat(titles()).containsExactly("Dune");
    }

    @Test
    void importsWithCharsetOfContentType() throws Exception {
        importCsv("text/csv;charset=ISO-8859-1",
                "title,author\nLes Misérables,Victor Hugo".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isCreated());

        assertThat(titles()).containsExactly("Les Misérables");
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        importCsv("text/csv", "title,author\nLes Misérables,Victor Hugo".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Victor Hugo\n",
            "title,author\nDune,Frank Herbert\n  ,Victor Hugo\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n"})
    void importsNothingWhenValueIsMissing(String csv) throws Exception {
        importCsv(csv)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(startsWith("Book 2 of the file: ")));

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"})
    void importsNothingWhenMalformed(String csv) throws Exception {

        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenTitleIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Jane Austen\n")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(startsWith("Book 2 of the file: title")));

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportOfOtherContentType() throws Exception {
        importCsv("application/json", "{}".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String export() throws Exception {
        MockHttpServletResponse response = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        MediaType contentType = MediaType.parseMediaType(response.getContentType());
        assertThat(contentType.isCompatibleWith(MediaType.parseMediaType("text/csv"))).isTrue();
        assertThat(contentType.getCharset()).isEqualTo(StandardCharsets.UTF_8);
        return new String(response.getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return importCsv("text/csv", csv.getBytes(StandardCharsets.UTF_8));
    }

    private ResultActions importCsv(String contentType, byte[] csv) throws Exception {
        return mvc.perform(post("/books/import").contentType(contentType).content(csv));
    }

    private List<String> titles() {
        return library.listBooks().stream().map(Book::getTitle).toList();
    }

}
