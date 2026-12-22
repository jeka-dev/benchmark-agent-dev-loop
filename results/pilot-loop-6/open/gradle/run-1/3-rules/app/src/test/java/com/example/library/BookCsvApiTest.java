package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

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
    void exportsOnlyTheHeaderWhenLibraryIsEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsOneLinePerBook() throws Exception {
        long dune = save("Dune", "Frank Herbert");
        long emma = save("Emma", "Jane Austen");
        mvc.perform(post("/books/{id}/loans", emma).contentType(MediaType.APPLICATION_JSON)
                .content("{\"borrower\": \"Alice\"}")).andExpect(status().isCreated());

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + emma + ",Emma,Jane Austen,false\r\n");
    }

    @Test
    void exportQuotesSpecialCharactersAndKeepsAccents() throws Exception {
        long id = save("Say \"hi\"\nnow", "Brontë, Émilie");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + id + ",\"Say \"\"hi\"\"\nnow\",\"Brontë, Émilie\",true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\nEmma,Jane Austen\n")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Emma", "Jane Austen", true));
    }

    @Test
    void importsQuotedAndAccentedValues() throws Exception {
        importCsv("title,author\r\n\"Say \"\"hi\"\"\nnow\",\"Brontë, Émilie\"\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));

        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor)
                .containsExactly(tuple("Say \"hi\"\nnow", "Brontë, Émilie"));
    }

    @Test
    void importIgnoresByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromHeaderAlone() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,   \n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenAValueIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n",
            "author,title\nFrank Herbert,Dune\n",
            "Dune,Frank Herbert\n",
            "\n",
            ""
    })
    void importsNothingWhenCsvIsInvalid(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenAValueIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importRequiresCsvContentType() throws Exception {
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
        return new String(body, StandardCharsets.UTF_8);
    }

    /** Sends UTF-8 bytes without declaring a charset, as most clients do. */
    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
