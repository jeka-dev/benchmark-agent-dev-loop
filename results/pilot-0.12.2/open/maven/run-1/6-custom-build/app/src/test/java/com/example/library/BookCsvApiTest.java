package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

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
        long miserables = save("Les Misérables 悲惨", "Victor Hugo");
        mvc.perform(post("/books/{id}/loans", dune)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"borrower\": \"Alice\"}"))
                .andExpect(status().isCreated());

        assertThat(export()).isEqualTo("""
                id,title,author,available
                %d,Dune,Frank Herbert,false
                %d,Les Misérables 悲惨,Victor Hugo,true
                """.formatted(dune, miserables).replace("\n", "\r\n"));
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long comma = save("Eats, Shoots", "Lynne Truss");
        long quote = save("The \"Best\" Book", "A");
        long lineBreak = save("Two\nLines", "B");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Book\",A,true\r\n"
                + lineBreak + ",\"Two\nLines\",B,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Dune,Frank Herbert
                "Eats, Shoots",Lynne Truss
                "The ""Best"" Book",A
                "Two
                Lines",B
                Les Misérables 悲惨,Victor Hugo
                """)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(5));

        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Eats, Shoots", "Lynne Truss", true),
                        tuple("The \"Best\" Book", "A", true),
                        tuple("Two\nLines", "B", true),
                        tuple("Les Misérables 悲惨", "Victor Hugo", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "title,author\nDune,Frank Herbert\n\n",
            "\uFEFFtitle,author\nDune,Frank Herbert\n"
    })
    void acceptsUsualFileVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));

        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor)
                .containsExactly(tuple("Dune", "Frank Herbert"));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void usesTheCharsetOfTheContentType() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nLes Misérables,Victor Hugo".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,   \n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenValueIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // too many values
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            // malformed quoting
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n",
            // wrong or missing header
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n"
    })
    void importsNothingWhenMalformed(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void reportsTheInvalidRecord() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n,Jane Austen\n")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Record 3: title must not be blank"));
    }

    @Test
    void rejectsTitleTooLongForTheDatabase() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",A\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv")
                        .content("title,author\nLes Misérables,Victor Hugo".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOtherContentTypes() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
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
