package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.book.BookRepository;
import com.example.library.book.BookRequest;
import com.example.library.book.BookResponse;
import com.example.library.book.BookService;
import com.example.library.loan.LoanRepository;
import com.example.library.loan.LoanRequest;
import com.example.library.loan.LoanService;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class BookCsvApiTest {

    private static final String EXPORT_HEADER = "id,title,author,available\r\n";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BookService bookService;

    @Autowired
    private LoanService loanService;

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
        assertThat(exportCsv()).isEqualTo(EXPORT_HEADER);
    }

    @Test
    void exportsBooksWithAvailability() throws Exception {
        long first = createBook("Les Misérables 雨", "Victor Hugo");
        long second = createBook("Emma", "Jane Austen");
        loanService.borrow(second, new LoanRequest("Alice"));

        assertThat(exportCsv()).isEqualTo(EXPORT_HEADER
                + first + ",Les Misérables 雨,Victor Hugo,true\r\n"
                + second + ",Emma,Jane Austen,false\r\n");
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long comma = createBook("Eats, Shoots", "Lynne Truss");
        long quote = createBook("The \"Best\" Of", "A");
        long lineBreak = createBook("Two\nLines", "B");

        assertThat(exportCsv()).isEqualTo(EXPORT_HEADER
                + comma + ",\"Eats, Shoots\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Of\",A,true\r\n"
                + lineBreak + ",\"Two\nLines\",B,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\nLes Misérables 雨,Victor Hugo\n\"Eats, \"\"Shoots\"\"\nLeaves\",Lynne Truss\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 2}", JsonCompareMode.STRICT));

        assertThat(bookService.findAll())
                .extracting(BookResponse::title, BookResponse::author, BookResponse::available)
                .containsExactly(
                        tuple("Les Misérables 雨", "Victor Hugo", true),
                        tuple("Eats, \"Shoots\"\nLeaves", "Lynne Truss", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "\uFEFFtitle,author\nDune,Frank Herbert\n",
            "title,author\nDune,Frank Herbert\n\n"
    })
    void acceptsCommonCsvVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));

        assertThat(bookService.findAll()).extracting(BookResponse::title).containsExactly("Dune");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // Always after a valid line
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n  ,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsMissingValueAndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // Too many values
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            // Wrong or missing header
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            // Malformed quoting
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n"
    })
    void rejectsMalformedCsvAndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitleAndImportsNothing() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",A\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void errorNamesTheInvalidRecord() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n,Jane Austen\n")
                .andExpect(jsonPath("$.detail").value("Record 3: title must not be blank"));
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        byte[] latin1 = "title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOtherContentTypes() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private long createBook(String title, String author) {
        return bookService.create(new BookRequest(title, author)).id();
    }

    private String exportCsv() throws Exception {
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
