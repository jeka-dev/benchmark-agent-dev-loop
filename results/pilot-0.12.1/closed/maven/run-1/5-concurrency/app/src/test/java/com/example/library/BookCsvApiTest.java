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
import java.nio.charset.Charset;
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
    void exportsOnlyHeaderWhenLibraryIsEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\n");
    }

    @Test
    void exportsBooksAsUtf8Csv() throws Exception {
        long dune = save("Dune", "Frank Herbert", true);
        long miserables = save("Les Misérables", "Victor Hugo", false);

        assertThat(export()).isEqualTo("""
                id,title,author,available
                %d,Dune,Frank Herbert,true
                %d,Les Misérables,Victor Hugo,false
                """.formatted(dune, miserables));
    }

    @Test
    void quotesExportedValuesHoldingSpecialCharacters() throws Exception {
        long comma = save("Eats, Shoots & Leaves", "Lynne Truss", true);
        long quote = save("The \"Best\" Book", "Someone", true);
        long lineBreak = save("Two\nLines", "Someone", true);

        assertThat(export()).isEqualTo("id,title,author,available\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\n"
                + quote + ",\"The \"\"Best\"\" Book\",Someone,true\n"
                + lineBreak + ",\"Two\nLines\",Someone,true\n");
    }

    @Test
    void exportsCsvWhateverTheAcceptHeader() throws Exception {
        mvc.perform(get("/books/export").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"));
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\nLes Misérables,Victor Hugo\n")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"imported\": 2}"))
                .andExpect(jsonPath("$.length()").value(1));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Les Misérables", "Victor Hugo", true));
    }

    @Test
    void importsQuotedValuesWithWindowsLineEndings() throws Exception {
        importCsv("title,author\r\n\"Eats, Shoots\",\"Truss \"\"L\"\"\"\r\n\"Two\nLines\",Someone")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor)
                .containsExactlyInAnyOrder(tuple("Eats, Shoots", "Truss \"L\""), tuple("Two\nLines", "Someone"));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void importsContentStartingWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n").andExpect(status().isCreated());

        assertThat(books.count()).isEqualTo(1);
    }

    @Test
    void importsContentInDeclaredCharset() throws Exception {
        importBytes("text/csv;charset=ISO-8859-1", "title,author\nÉmile,Rousseau\n", StandardCharsets.ISO_8859_1)
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Émile");
    }

    @Test
    void rejectsContentNotInUtf8WhenNoCharsetIsDeclared() throws Exception {
        importBytes("text/csv", "title,author\nÉmile,Rousseau\n", StandardCharsets.ISO_8859_1)
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Frank Herbert\n,Someone\n",
            "Dune,Frank Herbert\nEmma,\n",
            "Dune,Frank Herbert\n  ,Someone\n",
            "Dune,Frank Herbert\nEmma,\"  \"\n",
            "Dune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenAnyValueIsMissingOrBlank(String lines) throws Exception {
        importCsv("title,author\n" + lines).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void reportsMissingValueRatherThanTooLongOne() throws Exception {
        importCsv("title,author\n" + "x".repeat(256) + ", \n").andExpect(status().isUnprocessableContent());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Frank Herbert\nEmma,Jane,Austen\n",
            "Dune,Frank Herbert\n\"Emma,Jane Austen\n",
            "Dune,Frank Herbert\n\"Em\"ma,Jane Austen\n"
    })
    void importsNothingWhenAnyLineIsMalformed(String lines) throws Exception {
        importCsv("title,author\n" + lines).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenAnyValueIsTooLongToStore() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Dune,Frank Herbert\n", "author,title\nFrank Herbert,Dune\n"})
    void rejectsImportWithoutExpectedHeader(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportOfOtherContentTypes() throws Exception {
        importBytes("application/json", "{}", StandardCharsets.UTF_8).andExpect(status().isUnsupportedMediaType());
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
        return importBytes("text/csv", csv, StandardCharsets.UTF_8);
    }

    private ResultActions importBytes(String contentType, String csv, Charset charset) throws Exception {
        return mvc.perform(post("/books/import").contentType(contentType).content(csv.getBytes(charset)));
    }
}
