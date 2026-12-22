package com.example.library;

import static java.nio.charset.StandardCharsets.UTF_8;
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
    void exportsOneLinePerBookWithItsAvailability() throws Exception {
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
    void exportQuotesSpecialCharactersAndUsesUtf8() throws Exception {
        long comma = save("Eats, Shoots & Leaves", "Lynne Truss");
        long quote = save("The \"Best\" Book", "Zoë 村上");
        long lineBreak = save("Two\nLines", "Anon");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Book\",Zoë 村上,true\r\n"
                + lineBreak + ",\"Two\nLines\",Anon,true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String newline) throws Exception {
        importCsv(String.join(newline,
                "title,author",
                "Dune,Frank Herbert",
                "\"Eats, Shoots & Leaves\",Lynne Truss",
                "\"The \"\"Best\"\" Book\",Zoë 村上",
                "\"Two\nLines\",Anon"))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"imported\": 4}"))
                .andExpect(jsonPath("$.length()").value(1));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Eats, Shoots & Leaves", "Lynne Truss", true),
                        tuple("The \"Best\" Book", "Zoë 村上", true),
                        tuple("Two\nLines", "Anon", true));
    }

    @Test
    void importAddsToExistingBooks() throws Exception {
        save("Emma", "Jane Austen");

        importCsv("title,author\nDune,Frank Herbert\n").andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactlyInAnyOrder("Emma", "Dune");
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void importAcceptsByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Frank Herbert\n,Jane Austen\n",
        "title,author\nDune,Frank Herbert\n  ,Jane Austen\n",
        "title,author\nDune,Frank Herbert\nEmma,\n",
        "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
        "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenAnyValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(startsWith("Book 2: ")));

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
        "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
        "author,title\nFrank Herbert,Dune\n",
        "Dune,Frank Herbert\n",
        ""
    })
    void importsNothingWhenCsvIsMalformed(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void blankValueOutweighsTooLongOneOnAnEarlierLine() throws Exception {
        importCsv("title,author\n" + "x".repeat(256) + ",Anon\nEmma,\n")
                .andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenAnyTitleIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Anon\n")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(startsWith("Book 2: title")));

        assertThat(books.count()).isZero();
    }

    @Test
    void importRejectsOtherContentTypes() throws Exception {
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
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(UTF_8)));
    }
}
