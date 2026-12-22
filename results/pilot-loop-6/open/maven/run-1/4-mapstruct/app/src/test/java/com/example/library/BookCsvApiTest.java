package com.example.library;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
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
    void exportsOnlyHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksQuotingSpecialValues() throws Exception {
        long plain = save("Les Misérables 雪", "Victor Hugo", true);
        long comma = save("Eats, Shoots & Leaves", "Lynne Truss", false);
        long quote = save("The \"Best\" Of", "Anon", true);
        long lineBreak = save("Two\nlines", "Carriage\rReturn", true);

        assertThat(export()).isEqualTo(String.join("\r\n",
                "id,title,author,available",
                plain + ",Les Misérables 雪,Victor Hugo,true",
                comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,false",
                quote + ",\"The \"\"Best\"\" Of\",Anon,true",
                lineBreak + ",\"Two\nlines\",\"Carriage\rReturn\",true",
                ""));
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables 雪,Victor Hugo
                "Eats, Shoots & Leaves",Lynne Truss
                "The ""Best"" Of","Two
                lines"
                """)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string("{\"imported\":3}"));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables 雪", "Victor Hugo", true),
                        tuple("Eats, Shoots & Leaves", "Lynne Truss", true),
                        tuple("The \"Best\" Of", "Two\nlines", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert",
            "title,author\r\nDune,Frank Herbert\r\n",
            "\uFEFFtitle,author\nDune,Frank Herbert\n\n"
    })
    void importsCommonFileVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Dune");
    }

    @Test
    void honoursDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nLes Misérables,Victor Hugo\n".getBytes("ISO-8859-1")))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // blank values, on the last line or before valid ones
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,  \n",
            "title,author\n\"\",Jane Austen\nDune,Frank Herbert\n",
            // no author at all
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsMissingValueWithoutImportingAnything(String csv) throws Exception {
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
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "\n",
            ""
    })
    void rejectsInvalidFileWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongValue() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Anon\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"title,author\nDune,Frank Herbert\n ,Anon\n", "title,author\nDune,Frank Herbert\n ,Anon"})
    void reportsLineInError(String csv) throws Exception {
        importCsv(csv)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(startsWith("Line 3: ")))
                .andExpect(jsonPath("$.detail").value(containsString("title")));
    }

    @Test
    void rejectsImportThatIsNotCsv() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String export() throws Exception {
        var response = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse();
        return new String(response.getContentAsByteArray(), UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(UTF_8)));
    }

    private long save(String title, String author, boolean available) {
        Book book = new Book(title, author);
        book.setAvailable(available);
        return books.save(book).getId();
    }
}
