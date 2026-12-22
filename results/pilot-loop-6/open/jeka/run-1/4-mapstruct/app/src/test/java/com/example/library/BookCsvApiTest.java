package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.Loan;
import com.example.library.loan.LoanRepository;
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

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
    void exportsOnlyHeaderWhenLibraryIsEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\n");
    }

    @Test
    void exportsBooks() throws Exception {
        Book dune = books.save(new Book("Dune", "Frank Herbert"));
        Book borrowed = new Book("Les Misérables", "Victor Hugo");
        Loan loan = new Loan(borrowed, "Alice");
        books.save(borrowed);
        loans.save(loan);

        assertThat(export()).isEqualTo("""
                id,title,author,available
                %d,Dune,Frank Herbert,true
                %d,Les Misérables,Victor Hugo,false
                """.formatted(dune.getId(), borrowed.getId()));
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        Book book = books.save(new Book("The \"Best\"\nof", "Herbert, Frank"));

        assertThat(export()).isEqualTo("id,title,author,available\n"
                + book.getId() + ",\"The \"\"Best\"\"\nof\",\"Herbert, Frank\",true\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Dune,Frank Herbert
                Les Misérables,Victor Hugo
                "The ""Best""
                of","Herbert, Frank"
                """)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}"));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("The \"Best\"\nof", "Herbert, Frank", true));
    }

    @Test
    void importsFileWithByteOrderMarkAndWindowsLineBreaks() throws Exception {
        importCsv("\uFEFFtitle,author\r\nDune,Frank Herbert\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));

        assertThat(books.findAll()).extracting(Book::getAuthor).containsExactly("Frank Herbert");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            ",Jane Austen",
            "  ,Jane Austen",
            "Emma,",
            "Emma,\" \"",
            "Emma"
    })
    void importsNothingWhenAnyValueIsMissingOrBlank(String invalidLine) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + invalidLine + "\n")
                .andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Emma,Jane,Austen",
            "\"Emma,Jane Austen",
            "\"Emma\"x,Jane Austen"
    })
    void importsNothingWhenAnyLineIsMalformed(String invalidLine) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + invalidLine + "\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenAnyTitleIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Jane Austen\n")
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
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
