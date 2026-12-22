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

    // --- export ---

    @Test
    void exportsOnlyHeaderWhenLibraryIsEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksInUtf8() throws Exception {
        long dune = books.save(new Book("Dune", "Frank Herbert")).getId();
        Book borrowed = new Book("L'Étranger 異邦人", "Albert Camus");
        borrowed.setAvailable(false);
        long etranger = books.save(borrowed).getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + etranger + ",L'Étranger 異邦人,Albert Camus,false\r\n");
    }

    @Test
    void quotesSpecialValuesInExport() throws Exception {
        long id1 = books.save(new Book("Eats, Shoots & Leaves", "Lynne \"Punctuation\" Truss")).getId();
        long id2 = books.save(new Book("Two\nlines", "Two\r\nlines")).getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + id1 + ",\"Eats, Shoots & Leaves\",\"Lynne \"\"Punctuation\"\" Truss\",true\r\n"
                + id2 + ",\"Two\nlines\",\"Two\r\nlines\",true\r\n");
    }

    // --- import ---

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String lineBreak) throws Exception {
        importCsv(String.join(lineBreak,
                "title,author",
                "Dune,Frank Herbert",
                "\"Eats, Shoots & Leaves\",\"Lynne \"\"Punctuation\"\" Truss\"",
                "\"Two\nlines\",L'Étranger 異邦人",
                ""))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"imported\": 3}"));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Eats, Shoots & Leaves", "Lynne \"Punctuation\" Truss", true),
                        tuple("Two\nlines", "L'Étranger 異邦人", true));
    }

    @Test
    void addsImportedBooksToExistingOnes() throws Exception {
        books.save(new Book("Emma", "Jane Austen"));

        importCsv("title,author\nDune,Frank Herbert").andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactlyInAnyOrder("Emma", "Dune");
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void ignoresByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void honoursRequestCharset() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nL'Étranger,Albert Camus".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("L'Étranger");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            ",Jane Austen",
            "   ,Jane Austen",
            "\"\",Jane Austen",
            "Emma,",
            "Emma,   ",
            "Emma",
            ","
    })
    void importsNothingWhenAnyValueIsMissingOrBlank(String invalidLine) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + invalidLine).andExpect(status().is(422));
        importCsv("title,author\n" + invalidLine + "\nDune,Frank Herbert\n").andExpect(status().is(422));

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenAnyValueIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Jane Austen\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Dune,Frank Herbert\n", "author,title\nFrank Herbert,Dune\n", "title\nDune\n"})
    void rejectsImportWithoutExpectedHeader(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotValidUtf8() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv")
                        .content("title,author\nL'Étranger,Albert Camus".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotCsv() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Emma,Jane Austen,1815", "\"Emma,Jane Austen"})
    void importsNothingWhenAnyLineIsMalformed(String malformedLine) throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + malformedLine).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    // --- helpers ---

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
