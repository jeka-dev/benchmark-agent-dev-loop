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
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksAsUtf8() throws Exception {
        long first = books.save(new Book("Les Misérables", "Victor Hugo")).getId();
        Book onLoan = new Book("源氏物語", "紫式部");
        onLoan.setAvailable(false);
        long second = books.save(onLoan).getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + first + ",Les Misérables,Victor Hugo,true\r\n"
                + second + ",源氏物語,紫式部,false\r\n");
    }

    @Test
    void exportQuotesSpecialValues() throws Exception {
        long first = books.save(new Book("Eats, Shoots", "The \"Author\"")).getId();
        long second = books.save(new Book("Two\nlines", "A")).getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + first + ",\"Eats, Shoots\",\"The \"\"Author\"\"\",true\r\n"
                + second + ",\"Two\nlines\",A,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\nLes Misérables,Victor Hugo\r\n\"Eats, \"\"Shoots\"\"\",\"Two\nlines\"\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("Eats, \"Shoots\"", "Two\nlines", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert",
            "title,author\nDune,Frank Herbert\n\n",
            "\uFEFFtitle,author\nDune,Frank Herbert\n"
    })
    void acceptsCommonFileVariations(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Dune");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,",
            ",Frank Herbert",
            "\"  \",Frank Herbert",
            "Dune,  ",
            "Dune"
    })
    void importsNothingWhenAnyLineLacksAValue(String invalidLine) throws Exception {
        importCsv("title,author\nEmma,Jane Austen\n" + invalidLine + "\n").andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Frank Herbert,1965",
            "\"Dune,Frank Herbert",
            "\"Dune\"x,Frank Herbert"
    })
    void importsNothingWhenAnyLineIsMalformed(String invalidLine) throws Exception {
        importCsv("title,author\nEmma,Jane Austen\n" + invalidLine + "\n").andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenAValueIsTooLong() throws Exception {
        importCsv("title,author\nEmma,Jane Austen\n" + "x".repeat(256) + ",A\n").andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Dune,Frank Herbert\n", "author,title\nFrank Herbert,Dune\n"})
    void rejectsMissingOrWrongHeader(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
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
                .contentType(MediaType.parseMediaType("text/csv"))
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
