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
import com.example.library.loan.LoanService;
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
    private LoanService loanService;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\n");
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = save("Dune", "Frank Herbert");
        long etranger = save("L'Étranger", "Albert Camus");
        loanService.borrowBook(dune, "Alice");

        assertThat(export()).isEqualTo("""
                id,title,author,available
                %d,Dune,Frank Herbert,false
                %d,L'Étranger,Albert Camus,true
                """.formatted(dune, etranger));
    }

    @Test
    void quotesSpecialCharactersOnExport() throws Exception {
        long comma = save("Eats, Shoots & Leaves", "Lynne Truss");
        long quote = save("The \"Best\" Book", "Someone");
        long lineBreak = save("Two\nlines", "Carriage\rreturn");

        assertThat(export()).isEqualTo("id,title,author,available\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\n"
                + quote + ",\"The \"\"Best\"\" Book\",Someone,true\n"
                + lineBreak + ",\"Two\nlines\",\"Carriage\rreturn\",true\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String lineBreak) throws Exception {
        String csv = String.join(lineBreak,
                "title,author",
                "L'Étranger,Albert Camus",
                "\"Eats, Shoots & Leaves\",Lynne Truss",
                "\"The \"\"Best\"\" Book\",\"Some\none\"",
                "");

        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}"));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("L'Étranger", "Albert Camus", true),
                        tuple("Eats, Shoots & Leaves", "Lynne Truss", true),
                        tuple("The \"Best\" Book", "Some\none", true));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void acceptsByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void honoursDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType(MediaType.parseMediaType("text/csv;charset=ISO-8859-1"))
                        .content("title,author\nL'Étranger,Albert Camus\n".getBytes(ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("L'Étranger");
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        importBytes("title,author\nL'Étranger,Albert Camus\n".getBytes(ISO_8859_1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nEmma,\"  \"\nDune,Frank Herbert\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsImportWithMissingOrBlankValueEntirely(String csv) throws Exception {
        importCsv(csv).andExpect(status().is(422));
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // too many values
            "title,author\nDune,Frank Herbert\nEmma,Jane,Austen\n",
            // wrong or missing header
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            // malformed quoting
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n"
    })
    void rejectsInvalidImportEntirely(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongValueEntirely() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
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
        return new String(body, UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return importBytes(csv.getBytes(UTF_8));
    }

    private ResultActions importBytes(byte[] body) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(body));
    }
}
