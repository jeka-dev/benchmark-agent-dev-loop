package com.example.library;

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
    void exportsOnlyHeaderWithoutBooks() throws Exception {
        assertEquals("id,title,author,available\r\n", export());
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = save("Dune", "Frank Herbert");
        long emma = save("Emma", "Jane Austen");
        loanService.borrow(emma, "Alice");

        assertEquals("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + emma + ",Emma,Jane Austen,false\r\n", export());
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long id = save("Say \"hi\", twice", "Line 1\nLine 2");

        assertEquals("id,title,author,available\r\n"
                + id + ",\"Say \"\"hi\"\", twice\",\"Line 1\nLine 2\",true\r\n", export());
    }

    @Test
    void exportIsUtf8() throws Exception {
        long id = save("L'Étranger 本", "Émile");

        assertEquals("id,title,author,available\r\n" + id + ",L'Étranger 本,Émile,true\r\n", export());
    }

    @Test
    void exportIgnoresAcceptHeader() throws Exception {
        mvc.perform(get("/books/export").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String lineBreak) throws Exception {
        importCsv(String.join(lineBreak, "title,author", "Dune,Frank Herbert", "Emma,Jane Austen", ""))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"imported\": 2}"));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].author").value("Frank Herbert"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Emma"));
    }

    @Test
    void importsQuotedValues() throws Exception {
        importCsv("title,author\n\"Say \"\"hi\"\", twice\",\"Line 1\nLine 2\"")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));

        assertSaved("Say \"hi\", twice", "Line 1\nLine 2");
    }

    @Test
    void importsUtf8ByDefaultWithOrWithoutByteOrderMark() throws Exception {
        importCsv("title,author\nL'Étranger 本,Émile").andExpect(status().isCreated());
        assertSaved("L'Étranger 本", "Émile");

        books.deleteAll();
        importCsv("\uFEFFtitle,author\nL'Étranger 本,Émile").andExpect(status().isCreated());
        assertSaved("L'Étranger 本", "Émile");
    }

    @Test
    void importHonorsDeclaredCharset() throws Exception {
        importCsv("text/csv;charset=ISO-8859-1", "title,author\nL'Étranger,Émile".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isCreated());
        assertSaved("L'Étranger", "Émile");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen",
            "title,author\nDune,Frank Herbert\nEmma,",
            "title,author\nDune,Frank Herbert\n  ,Jane Austen",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"",
            "title,author\nDune,Frank Herbert\nEmma"
    })
    void rejectsCsvWithMissingValueWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert",
            "author,title\nFrank Herbert,Dune",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen"
    })
    void rejectsMalformedCsvWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void rejectsTooLongValue() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(Book.MAX_TEXT_LENGTH + 1) + ",Jane Austen")
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void rejectsBytesInvalidForTheCharset() throws Exception {
        importCsv("text/csv", "title,author\nL'Étranger,Camus".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void importAcceptsOnlyCsv() throws Exception {
        importCsv("application/json", "{}".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return importCsv("text/csv", csv.getBytes(StandardCharsets.UTF_8));
    }

    private ResultActions importCsv(String contentType, byte[] body) throws Exception {
        return mvc.perform(post("/books/import").contentType(contentType).content(body));
    }

    private long save(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private void assertSaved(String title, String author) {
        List<Book> saved = books.findAll(Sort.by("id"));
        assertEquals(1, saved.size());
        assertEquals(title, saved.getFirst().getTitle());
        assertEquals(author, saved.getFirst().getAuthor());
    }

}
