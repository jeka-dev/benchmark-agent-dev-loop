package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.startsWith;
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
    void exportsOneLinePerBookWithAvailability() throws Exception {
        long dune = save("Dune", "Frank Herbert");
        long emma = save("Emma", "Jane Austen");
        mvc.perform(post("/books/{id}/loans", emma)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"borrower\": \"Alice\"}"))
                .andExpect(status().isCreated());

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + emma + ",Emma,Jane Austen,false\r\n");
    }

    @Test
    void exportQuotesSpecialCharactersAndKeepsUnicode() throws Exception {
        long comma = save("Eats, Shoots & Leaves", "Lynne Truss");
        long quote = save("The \"Best\" Of", "Line\nBreak");
        long unicode = save("L'Étranger 異邦人", "Camus 📚");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Of\",\"Line\nBreak\",true\r\n"
                + unicode + ",L'Étranger 異邦人,Camus 📚,true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String lineEnd) throws Exception {
        String csv = String.join(lineEnd,
                "title,author",
                "Dune,Frank Herbert",
                "\"Eats, Shoots & Leaves\",Lynne Truss",
                "\"The \"\"Best\"\" Of\",\"Line\nBreak\"",
                "L'Étranger 異邦人,Camus 📚");

        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"imported\": 4}", JsonCompareMode.STRICT));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Eats, Shoots & Leaves", "Lynne Truss", true),
                        tuple("The \"Best\" Of", "Line\nBreak", true),
                        tuple("L'Étranger 異邦人", "Camus 📚", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"title,author", "title,author\n", "title,author\r\n\r\n"})
    void importsNothingFromHeaderOnly(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void importAcceptsByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importHonoursDeclaredCharset() throws Exception {
        importCsv("title,author\nL'Étranger,Camus\n", "text/csv;charset=ISO-8859-1", StandardCharsets.ISO_8859_1)
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("L'Étranger");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,   \nPersuasion,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importWithMissingOrBlankValueIsUnprocessableAsAWhole(String csv) throws Exception {
        importCsv(csv)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(startsWith("Record 3: ")));
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEats, Shoots & Leaves,Lynne Truss\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "\n",
            ""
    })
    void malformedImportIsBadRequestAsAWhole(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void importRejectsTooLongTitleAndNamesTheRecord() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Jane Austen\n")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(startsWith("Record 3: title ")));
        assertThat(books.count()).isZero();
    }

    @Test
    void importRejectsBytesThatAreNotUtf8() throws Exception {
        importCsv("title,author\nL'Étranger,Camus\n", "text/csv", StandardCharsets.ISO_8859_1)
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void importRequiresCsvContentType() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n", "application/json", StandardCharsets.UTF_8)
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
        return importCsv(csv, "text/csv", StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv, String contentType, Charset encoding) throws Exception {
        return mvc.perform(post("/books/import").contentType(contentType).content(csv.getBytes(encoding)));
    }

    private long save(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }
}
