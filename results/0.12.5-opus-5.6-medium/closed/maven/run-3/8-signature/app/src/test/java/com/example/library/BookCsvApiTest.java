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
import com.example.library.loan.LoanService;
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
    void exportsBooksQuotingSpecialCharacters() throws Exception {
        long plain = save("Les Misérables", "Victor Hugo");
        long comma = save("Eats, Shoots & Leaves", "Lynne Truss");
        long quote = save("The \"Best\" Book", "Line\nBreak");
        loanService.borrowBook(plain, "Alice");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain + ",Les Misérables,Victor Hugo,false\r\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Book\",\"Line\nBreak\",true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String lineBreak) throws Exception {
        importCsv(String.join(lineBreak,
                "title,author",
                "Les Misérables,Victor Hugo",
                "\"The \"\"Best\"\", Book\",\"Line\nBreak\""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("The \"Best\", Book", "Line\nBreak", true));
    }

    @Test
    void importsFileStartingWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n ,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsImportWithMissingOrBlankValueEntirely(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane,Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n",
            "author,title\nFrank Herbert,Dune\n",
            "Dune,Frank Herbert\n",
            "\n",
            ""
    })
    void rejectsMalformedImportEntirely(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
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
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType(MediaType.valueOf("text/csv"))
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
