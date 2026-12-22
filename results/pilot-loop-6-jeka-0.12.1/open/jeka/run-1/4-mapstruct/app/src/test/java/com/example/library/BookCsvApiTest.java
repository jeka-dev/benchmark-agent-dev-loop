package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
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

    // ---- Export

    @Test
    void export_emptyLibrary_returnsHeaderOnly() throws Exception {
        assertEquals("id,title,author,available\r\n", export());
    }

    @Test
    void export_returnsOneLinePerBook() throws Exception {
        long dune = books.save(new Book("Dune", "Frank Herbert")).getId();
        Book borrowed = new Book("Les Misérables 悲惨", "Victor Hugo");
        borrowed.setAvailable(false);
        long miserables = books.save(borrowed).getId();

        assertEquals("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + miserables + ",Les Misérables 悲惨,Victor Hugo,false\r\n", export());
    }

    @Test
    void export_quotesSpecialCharacters() throws Exception {
        long id = books.save(new Book("The \"Best\" of", "Herbert, Frank\nand others")).getId();

        assertEquals("id,title,author,available\r\n"
                + id + ",\"The \"\"Best\"\" of\",\"Herbert, Frank\nand others\",true\r\n", export());
    }

    @Test
    void export_ignoresAcceptHeader() throws Exception {
        mvc.perform(get("/books/export").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"));
    }

    // ---- Import

    @Test
    void import_createsBooks() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\nLes Misérables 悲惨,Victor Hugo\n")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(2));

        List<Book> saved = books.findAll(Sort.by("id"));
        assertEquals(List.of("Dune", "Les Misérables 悲惨"), saved.stream().map(Book::getTitle).toList());
        assertEquals(List.of("Frank Herbert", "Victor Hugo"), saved.stream().map(Book::getAuthor).toList());
        assertEquals(List.of(true, true), saved.stream().map(Book::isAvailable).toList());
    }

    @Test
    void import_readsQuotedValues() throws Exception {
        importCsv("title,author\r\n\"The \"\"Best\"\" of\",\"Herbert, Frank\nand others\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));

        Book book = books.findAll().getFirst();
        assertEquals("The \"Best\" of", book.getTitle());
        assertEquals("Herbert, Frank\nand others", book.getAuthor());
    }

    @Test
    void import_acceptsByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void import_headerOnly_importsNothing() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // Each one after a valid line
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n  ,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\n,\n",
            "title,author\nDune,Frank Herbert\nEmma\n",
            "title,author\nDune,Frank Herbert\n,Jane Austen,1815\n"
    })
    void import_missingOrBlankValue_returns422AndImportsNothing(String csv) throws Exception {
        importCsv(csv)
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("Record 3: ")));
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // Too many values
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            // Malformed quotes
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n",
            // Wrong or missing header
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            ""
    })
    void import_malformedCsv_returns400AndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void import_tooLongTitle_returns400AndImportsNothing() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Jane Austen\n")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("Record 3: title ")));
        assertEquals(0, books.count());
    }

    @Test
    void import_notCsv_returns415() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    // ---- Helpers

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(StandardCharsets.UTF_8)));
    }

}
