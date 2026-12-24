package com.example.library;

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
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BookCsvTest {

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
    void export_emptyLibrary_returnsOnlyHeader() throws Exception {
        expectExport("id,title,author,available\r\n");
    }

    @Test
    void export_returnsOneLinePerBook() throws Exception {
        long dune = givenBook("Dune", "Frank Herbert");
        long miserables = givenBook("Les Misérables 本", "Victor Hugo");
        loanService.borrowBook(dune, "Alice");

        expectExport("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,false\r\n"
                + miserables + ",Les Misérables 本,Victor Hugo,true\r\n");
    }

    @Test
    void export_quotesSpecialCharacters() throws Exception {
        long id = givenBook("The \"Best\" of\nPoe", "Poe, Edgar");

        expectExport("id,title,author,available\r\n"
                + id + ",\"The \"\"Best\"\" of\nPoe\",\"Poe, Edgar\",true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void import_createsAvailableBooks(String eol) throws Exception {
        importCsv(String.join(eol, "title,author", "Les Misérables 本,Victor Hugo", "Emma,Jane Austen", ""))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"imported\": 2}"));

        List<Book> all = books.findAll(Sort.by("id"));
        assertEquals(List.of("Les Misérables 本", "Emma"), all.stream().map(Book::getTitle).toList());
        assertEquals(List.of("Victor Hugo", "Jane Austen"), all.stream().map(Book::getAuthor).toList());
        assertEquals(List.of(true, true), all.stream().map(Book::isAvailable).toList());
    }

    @Test
    void import_readsQuotedValues() throws Exception {
        importCsv("title,author\n\"The \"\"Best\"\" of\nPoe\",\"Poe, Edgar\"\n").andExpect(status().isCreated());

        Book book = books.findAll().getFirst();
        assertEquals("The \"Best\" of\nPoe", book.getTitle());
        assertEquals("Poe, Edgar", book.getAuthor());
    }

    @Test
    void import_acceptsCharsetParameterAndByteOrderMark() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv;charset=UTF-8")
                        .content("\uFEFFtitle,author\nEmma,Jane Austen".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void import_onlyHeader_importsNothing() throws Exception {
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
    void import_missingValue_returns422AndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // too many values
            "title,author\nDune,Frank Herbert\nEmma,Jane,Austen\n",
            // quote never closed
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            // wrong or missing header
            "author,title\nFrank Herbert,Dune\n",
            "Dune,Frank Herbert\n",
            "\n",
            ""
    })
    void import_malformed_returns400AndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void import_tooLongTitle_returns400AndImportsNothing() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Jane Austen\n")
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void import_notUtf8_returns400AndImportsNothing() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv")
                        .content("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    private long givenBook(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }

    private void expectExport(String expected) throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().bytes(expected.getBytes(StandardCharsets.UTF_8)));
    }
}
