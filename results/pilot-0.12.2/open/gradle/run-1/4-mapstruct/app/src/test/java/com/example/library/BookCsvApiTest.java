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
    void exportsOnlyTheHeaderWhenLibraryIsEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsOneLinePerBook() throws Exception {
        long dune = save("Dune", "Frank Herbert", true);
        long emma = save("Emma", "Jane Austen", false);

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + emma + ",Emma,Jane Austen,false\r\n");
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long comma = save("Eats, Shoots & Leaves", "Lynne Truss", true);
        long quote = save("The \"Best\" Of", "Anon", true);
        long lineBreak = save("Two\nLines", "Anon", true);

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Of\",Anon,true\r\n"
                + lineBreak + ",\"Two\nLines\",Anon,true\r\n");
    }

    @Test
    void exportIsUtf8() throws Exception {
        save("Les Misérables 日本", "Victor Hugo", true);

        assertThat(export()).contains(",Les Misérables 日本,Victor Hugo,true");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Dune,Frank Herbert
                "Eats, Shoots & Leaves",Lynne Truss
                "The ""Best"" Of","Two
                Lines"
                Les Misérables 日本,Victor Hugo
                """)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.imported").value(4));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Eats, Shoots & Leaves", "Lynne Truss", true),
                        tuple("The \"Best\" Of", "Two\nLines", true),
                        tuple("Les Misérables 日本", "Victor Hugo", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\r\nDune,Frank Herbert\r\n",
        "title,author\nDune,Frank Herbert",
        "\uFEFFtitle,author\nDune,Frank Herbert\n"
    })
    void acceptsUsualFileVariations(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor)
                .containsExactly(tuple("Dune", "Frank Herbert"));
    }

    @Test
    void honoursDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Frank Herbert\n,Jane Austen\n",
        "title,author\nDune,Frank Herbert\nEmma,\n",
        "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
        "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenAValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void blankValueTakesPrecedenceOverTooLongOne() throws Exception {
        importCsv("title,author\n" + "x".repeat(256) + ",Anon\nEmma,\n")
                .andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        // too many values, always after a valid line
        "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
        // unterminated quote
        "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
        // wrong or missing header
        "Dune,Frank Herbert\n",
        "author,title\nFrank Herbert,Dune\n",
        ""
    })
    void importsNothingWhenTheFileIsMalformed(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenAValueIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Anon\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsBytesThatAreNotUtf8() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv")
                        .content("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotCsv() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private long save(String title, String author, boolean available) {
        Book book = new Book(title, author);
        book.setAvailable(available);
        return books.save(book).getId();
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
