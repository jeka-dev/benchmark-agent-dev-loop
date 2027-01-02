package com.example.library;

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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

    @Autowired
    private LibraryService library;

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
        long plain = library.addBook("Les Misérables", "Victor Hugo").getId();
        long special = library.addBook("The \"Best\", ever", "Line 1\nLine 2").getId();
        library.borrowBook(plain, "Alice");

        assertEquals("id,title,author,available\r\n"
                + plain + ",Les Misérables,Victor Hugo,false\r\n"
                + special + ",\"The \"\"Best\"\", ever\",\"Line 1\nLine 2\",true\r\n", export());
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables,Victor Hugo
                "The ""Best"", ever","Line 1
                Line 2"
                """)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 2}"));

        List<Book> imported = library.listBooks();
        assertEquals(List.of("Les Misérables", "The \"Best\", ever"), imported.stream().map(Book::getTitle).toList());
        assertEquals(List.of("Victor Hugo", "Line 1\nLine 2"), imported.stream().map(Book::getAuthor).toList());
        assertTrue(imported.stream().allMatch(Book::isAvailable));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "\uFEFFtitle,author\nDune,Frank Herbert\n\n"
    })
    void acceptsUsualFileVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
        assertEquals("Dune", library.listBooks().getFirst().getTitle());
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n  ,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"\",\"\"\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenValueIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "\n",
            ""
    })
    void importsNothingWhenMalformed(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void importsNothingWhenTitleIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",A\n").andExpect(status().isBadRequest());
        assertEquals(0, books.count());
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
                .contentType(MediaType.parseMediaType("text/csv"))
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
