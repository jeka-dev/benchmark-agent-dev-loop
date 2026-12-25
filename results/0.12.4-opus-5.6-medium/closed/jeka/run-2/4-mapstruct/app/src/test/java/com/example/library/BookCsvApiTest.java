package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"));
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = books.save(new Book("Dune", "Frank Herbert")).getId();
        Book borrowed = new Book("Les Misérables", "Victor Hugo");
        borrowed.setAvailable(false);
        long miserables = books.save(borrowed).getId();
        long special = books.save(new Book("One, \"two\"", "Line 1\nLine 2")).getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,true\r\n"
                + miserables + ",Les Misérables,Victor Hugo,false\r\n"
                + special + ",\"One, \"\"two\"\"\",\"Line 1\nLine 2\",true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n\"One, \"\"two\"\"\",\"Line 1\nLine 2\"\nLes Misérables,Victor Hugo\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}"));

        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("One, \"two\"", "Line 1\nLine 2", true),
                        tuple("Les Misérables", "Victor Hugo", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author",
            "title,author\r\n",
            "\uFEFFtitle,author\n"
    })
    void importsNothingFromHeaderOnly(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @Test
    void importsWithDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nLes Misérables,Hugo".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Les Misérables");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n"
    })
    void importsNothingFromInvalidCsv(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenAValueIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void missingValuePrevailsOverTooLongValue() throws Exception {
        importCsv("title,author\n" + "x".repeat(256) + ",\n")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Book 1: author must not be blank"));
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",A\n").andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsContentThatIsNotUtf8() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv")
                        .content("title,author\nLes Misérables,Hugo".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsOtherContentTypes() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
