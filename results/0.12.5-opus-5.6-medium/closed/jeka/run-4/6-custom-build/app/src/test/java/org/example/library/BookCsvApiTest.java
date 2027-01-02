package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
    void exportsOnlyHeaderWhenLibraryIsEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooks() throws Exception {
        long comma = library.createBook("Eats, Shoots & Leaves", "Lynne Truss").getId();
        long quote = library.createBook("The \"Best\" Of", "Zoë 村上").getId();
        long lineBreak = library.createBook("Two\nlines", "Someone").getId();
        library.borrowBook(quote, "Alice");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Of\",Zoë 村上,false\r\n"
                + lineBreak + ",\"Two\nlines\",Someone,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                "Eats, Shoots & Leaves",Lynne Truss
                "The ""Best"" Of",Zoë 村上
                "Two
                lines",Someone
                """)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"imported\": 3}"));

        assertThat(library.listBooks()).extracting(Book::getTitle)
                .containsExactly("Eats, Shoots & Leaves", "The \"Best\" Of", "Two\nlines");
        assertThat(library.listBooks()).extracting(Book::getAuthor)
                .containsExactly("Lynne Truss", "Zoë 村上", "Someone");
        assertThat(library.listBooks()).allMatch(Book::isAvailable);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n", // Windows line ends
            "title,author\nDune,Frank Herbert",       // no final line end
            "\uFEFFtitle,author\nDune,Frank Herbert"  // byte order mark
    })
    void importsCsvVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
        assertThat(library.listBooks()).extracting(Book::getTitle).containsExactly("Dune");
    }

    @Test
    void importsWithCharsetOfRequest() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nÉté,Zoë".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());
        assertThat(library.listBooks()).extracting(Book::getTitle).containsExactly("Été");
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n"})
    void importsNothingWhenValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "author,title\nFrank Herbert,Dune\n",
            "Dune,Frank Herbert\n",
            ""})
    void importsNothingFromMalformedCsv(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongValue() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv")
                        .content("title,author\nÉté,Zoë".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        byte[] csv = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(csv, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
