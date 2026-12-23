package com.example.library;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.example.library.loan.LoanRequest;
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
import org.springframework.test.json.JsonCompareMode;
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

    // --- Export ---

    @Test
    void exportsOnlyHeaderWhenLibraryIsEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksAsUtf8() throws Exception {
        long first = save("Les Misérables", "Victor Hugo");
        long second = save("吾輩は猫である", "夏目漱石");
        loanService.borrow(second, new LoanRequest("Alice"));

        assertThat(export()).isEqualTo("""
                id,title,author,available
                %d,Les Misérables,Victor Hugo,true
                %d,吾輩は猫である,夏目漱石,false
                """.formatted(first, second).replace("\n", "\r\n"));
    }

    @Test
    void quotesSpecialValuesOnExport() throws Exception {
        long comma = save("Eats, Shoots & Leaves", "Lynne Truss");
        long quote = save("The \"Best\" Book", "Anon");
        long lineBreak = save("Two\nlines", "Anon");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Book\",Anon,true\r\n"
                + lineBreak + ",\"Two\nlines\",Anon,true\r\n");
    }

    // --- Import ---

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String lineBreak) throws Exception {
        String csv = String.join(lineBreak,
                "title,author",
                "Les Misérables,Victor Hugo",
                "\"Eats, Shoots & Leaves\",Lynne Truss",
                "\"The \"\"Best\"\" Book\",\"Two\nlines\"",
                "");

        importCsv(csv.getBytes(UTF_8))
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}", JsonCompareMode.STRICT));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("Eats, Shoots & Leaves", "Lynne Truss", true),
                        tuple("The \"Best\" Book", "Two\nlines", true));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n".getBytes(UTF_8))
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 0}", JsonCompareMode.STRICT));
    }

    @Test
    void importsFileStartingWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n".getBytes(UTF_8)).andExpect(status().isCreated());

        assertThat(books.count()).isOne();
    }

    @Test
    void honoursCharsetOfContentType() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nLes Misérables,Victor Hugo\n".getBytes(ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,  \n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenAnyValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv.getBytes(UTF_8)).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // too many values
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            // missing or wrong header
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            // unterminated quote
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void importsNothingWhenContentIsMalformed(String csv) throws Exception {
        importCsv(csv.getBytes(UTF_8)).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsContentThatIsNotValidUtf8() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n".getBytes(ISO_8859_1))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotCsv() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    // --- Helpers ---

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

    private ResultActions importCsv(byte[] csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv));
    }
}
