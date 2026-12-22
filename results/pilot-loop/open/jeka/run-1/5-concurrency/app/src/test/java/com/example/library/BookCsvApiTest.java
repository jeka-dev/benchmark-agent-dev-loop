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
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertEquals("id,title,author,available\r\n", export());
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = library.createBook("Dune", "Frank Herbert").getId();
        long miserables = library.createBook("Les Misérables", "Victor Hugo").getId();
        library.borrowBook(miserables, "Alice");

        assertEquals("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + miserables + ",Les Misérables,Victor Hugo,false\r\n", export());
    }

    @Test
    void quotesSpecialCharactersOnExport() throws Exception {
        long quoted = library.createBook("The \"Best\" of", "Doe, Jane").getId();
        long multiline = library.createBook("Two\nlines", "X").getId();

        assertEquals("id,title,author,available\r\n"
                + quoted + ",\"The \"\"Best\"\" of\",\"Doe, Jane\",true\r\n"
                + multiline + ",\"Two\nlines\",X,true\r\n", export());
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\nLes Misérables,Victor Hugo\r\n"
                + "\"The \"\"Best\"\" of\",\"Doe, Jane\"\r\n\"Two\nlines\",X\r\n")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(3));

        List<Book> imported = library.listBooks();
        assertEquals(List.of("Les Misérables", "The \"Best\" of", "Two\nlines"),
                imported.stream().map(Book::getTitle).toList());
        assertEquals(List.of("Victor Hugo", "Doe, Jane", "X"), imported.stream().map(Book::getAuthor).toList());
        assertEquals(List.of(true, true, true), imported.stream().map(Book::isAvailable).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert",
            "title,author\nDune,Herbert\n",
            "\uFEFFtitle,author\nDune,Herbert\n"
    })
    void acceptsUnixLineEndingsAndByteOrderMark(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void honoursTheCharsetOfTheRequest() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());

        assertEquals("Émile", library.listBooks().getFirst().getTitle());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,1815\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n"
    })
    void importsNothingWhenMalformed(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n,Austen\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\n\"  \",Austen\n",
            "title,author\nDune,Herbert\nEmma\n"
    })
    void importsNothingWhenAValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @Test
    void importsNothingWhenAValueIsTooLong() throws Exception {
        importCsv("title,author\nDune,Herbert\n" + "x".repeat(256) + ",Austen\n").andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv")
                        .content("title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());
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
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }

}
