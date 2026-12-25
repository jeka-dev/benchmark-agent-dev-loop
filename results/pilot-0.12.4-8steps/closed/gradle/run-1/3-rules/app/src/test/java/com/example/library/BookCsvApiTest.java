package com.example.library;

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

    private static final MediaType TEXT_CSV = MediaType.valueOf("text/csv");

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
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = save("Dune", "Frank Herbert");
        long miserables = save("Les Misérables 悲惨世界", "Victor Hugo");
        mvc.perform(post("/books/{id}/loans", dune)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"borrower\": \"Alice\"}"))
                .andExpect(status().isCreated());

        assertThat(export()).isEqualTo("""
                id,title,author,available
                %d,Dune,Frank Herbert,false
                %d,Les Misérables 悲惨世界,Victor Hugo,true
                """.formatted(dune, miserables).replace("\n", "\r\n"));
    }

    @Test
    void quotesSpecialCharactersOnExport() throws Exception {
        long comma = save("Eats, Shoots", "Truss");
        long quote = save("The \"Best\"", "Someone");
        long lineBreak = save("Two\nlines", "Someone");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots\",Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\"\",Someone,true\r\n"
                + lineBreak + ",\"Two\nlines\",Someone,true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String lineBreak) throws Exception {
        String csv = String.join(lineBreak,
                "title,author",
                "Les Misérables 悲惨世界,Victor Hugo",
                "\"Eats, Shoots\",\"Lynne \"\"L\"\" Truss\"",
                "\"Two\nlines\",Someone",
                "");

        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(3));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables 悲惨世界", "Victor Hugo", true),
                        tuple("Eats, Shoots", "Lynne \"L\" Truss", true),
                        tuple("Two\nlines", "Someone", true));
    }

    @Test
    void importsFileWithByteOrderMarkAndNoFinalLineBreak() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {",Someone", "Emma,", "  ,Someone", "Emma,\"  \"", "Emma", ","})
    void importsNothingWhenAnyValueIsMissing(String invalidLine) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + invalidLine + "\n")
                .andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Emma,Jane Austen,extra",
            "\"Emma,Jane Austen",
            "\"Emma\"x,Jane Austen"
    })
    void importsNothingWhenAnyLineIsMalformed(String invalidLine) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + invalidLine + "\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenATitleIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "\n", "Dune,Frank Herbert\n", "author,title\nFrank Herbert,Dune\n"})
    void rejectsImportWithoutExpectedHeader(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportOfAnotherContentType() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private long save(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType(TEXT_CSV).content(csv));
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }
}
