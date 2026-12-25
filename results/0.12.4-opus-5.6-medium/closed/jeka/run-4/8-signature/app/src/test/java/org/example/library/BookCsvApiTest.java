package org.example.library;

import org.example.library.book.Book;
import org.example.library.book.BookRepository;
import org.example.library.loan.LoanRepository;
import org.example.library.loan.LoanService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Sort;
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
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Autowired
    LoanService loanService;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exportsOnlyHeaderWhenEmpty() throws Exception {
        assertEquals("id,title,author,available\r\n", export());
    }

    @Test
    void exportsBooks() throws Exception {
        long id1 = save("Les Misérables", "Victor Hugo");
        long id2 = save("Eats, Shoots", "Lynne \"LT\" Truss");
        long id3 = save("Two\nlines", "日本");
        loanService.borrow(id1, "Alice");

        assertEquals("id,title,author,available\r\n"
                + id1 + ",Les Misérables,Victor Hugo,false\r\n"
                + id2 + ",\"Eats, Shoots\",\"Lynne \"\"LT\"\" Truss\",true\r\n"
                + id3 + ",\"Two\nlines\",日本,true\r\n", export());
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\n"
                + "Les Misérables,Victor Hugo\n"
                + "\"Eats, Shoots\",\"Lynne \"\"LT\"\" Truss\"\n"
                + "\"Two\r\nlines\",日本\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}"));

        List<Book> saved = books.findAll(Sort.by("id"));
        assertEquals(List.of("Les Misérables", "Eats, Shoots", "Two\r\nlines"),
                saved.stream().map(Book::getTitle).toList());
        assertEquals(List.of("Victor Hugo", "Lynne \"LT\" Truss", "日本"),
                saved.stream().map(Book::getAuthor).toList());
        assertEquals(List.of(true, true, true), saved.stream().map(Book::isAvailable).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "\uFEFFtitle,author\nDune,Frank Herbert\n"
    })
    void acceptsCommonFileVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
        assertEquals("Dune", books.findAll().getFirst().getTitle());
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane,Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void rejectsInvalidFileWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsMissingValueWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",A\n").andExpect(status().isBadRequest());
        assertEquals(0, books.count());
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
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
