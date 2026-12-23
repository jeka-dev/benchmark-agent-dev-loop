package com.example.library;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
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

/** Exercises the CSV export and import through the full stack, down to the H2 database. */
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
    void exportsOneLinePerBook() throws Exception {
        long dune = save("Dune", "Frank Herbert", true);
        long miserables = save("Les Misérables 📚", "Victor Hugo", false);

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + miserables + ",Les Misérables 📚,Victor Hugo,false\r\n");
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long comma = save("Eats, Shoots & Leaves", "Lynne Truss", true);
        long quote = save("The \"Best\" Of", "O'Brien", true);
        long lineBreak = save("Two\nlines", "Carriage\rreturn", true);

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Of\",O'Brien,true\r\n"
                + lineBreak + ",\"Two\nlines\",\"Carriage\rreturn\",true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String eol) throws Exception {
        String csv = String.join(eol, "title,author", "Dune,Frank Herbert", "Les Misérables 📚,Victor Hugo", "");

        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Les Misérables 📚", "Victor Hugo", true));
    }

    @Test
    void importsQuotedValues() throws Exception {
        importCsv("""
                title,author
                "Eats, Shoots & Leaves","Truss, Lynne"
                "The ""Best"" Of","Two
                lines"
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor)
                .containsExactly(
                        tuple("Eats, Shoots & Leaves", "Truss, Lynne"),
                        tuple("The \"Best\" Of", "Two\nlines"));
    }

    @Test
    void importsWithoutTrailingLineBreakAndIgnoresEmptyLines() throws Exception {
        importCsv("title,author\n\nDune,Frank Herbert\n\nEmma,Jane Austen")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void importIgnoresByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n").andExpect(status().isCreated());

        assertThat(books.count()).isEqualTo(1);
    }

    @Test
    void importHonoursDeclaredCharset() throws Exception {
        importCsv("text/csv;charset=ISO-8859-1", "title,author\nLes Misérables,Victor Hugo\n".getBytes(ISO_8859_1))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    @Test
    void rejectsImportWithInvalidUtf8() throws Exception {
        importCsv("text/csv", "title,author\nLes Misérables,Victor Hugo\n".getBytes(ISO_8859_1))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // after a valid line, that must not be imported either
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,   \nUlysses,James Joyce\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsImportWithMissingOrBlankValueAsAWhole(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // too many values
            "title,author\nDune,Frank Herbert\nEmma,Jane,Austen\n",
            // malformed quoting
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n",
            // missing or wrong header
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "id,title,author,available\n1,Dune,Frank Herbert,true\n"
    })
    void rejectsMalformedImportAsAWhole(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportWithTooLongTitle() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(1001) + ",A\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotCsv() throws Exception {
        importCsv("application/json", "[]".getBytes(UTF_8)).andExpect(status().isUnsupportedMediaType());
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
        return new String(body, UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return importCsv("text/csv", csv.getBytes(UTF_8));
    }

    private ResultActions importCsv(String contentType, byte[] body) throws Exception {
        return mvc.perform(post("/books/import").contentType(contentType).content(body));
    }
}
