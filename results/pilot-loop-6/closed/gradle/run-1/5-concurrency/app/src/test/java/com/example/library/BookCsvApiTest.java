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

    @Test
    void exportsOnlyHeaderWhenLibraryIsEmpty() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void exportsBooksQuotingSpecialCharacters() throws Exception {
        long plain = books.save(new Book("Les Misérables", "Victor Hugo")).getId();
        long comma = books.save(new Book("Dune", "Herbert, Frank")).getId();
        long quote = books.save(new Book("The \"Best\" Book", "東野 圭吾")).getId();
        Book borrowed = new Book("Two\nLines", "Anon");
        borrowed.markBorrowed();
        long lineBreak = books.save(borrowed).getId();

        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(body, StandardCharsets.UTF_8)).isEqualTo(String.join("\r\n",
                "id,title,author,available",
                plain + ",Les Misérables,Victor Hugo,true",
                comma + ",Dune,\"Herbert, Frank\",true",
                quote + ",\"The \"\"Best\"\" Book\",東野 圭吾,true",
                lineBreak + ",\"Two\nLines\",Anon,false",
                ""));
    }

    @Test
    void exportsCsvWhateverTheAcceptHeader() throws Exception {
        mvc.perform(get("/books/export").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"));
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables,Victor Hugo
                Dune,"Herbert, Frank"
                "The ""Best"" Book",東野 圭吾
                "Two
                Lines",Anon
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(4));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("Dune", "Herbert, Frank", true),
                        tuple("The \"Best\" Book", "東野 圭吾", true),
                        tuple("Two\nLines", "Anon", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\r\nDune,Frank Herbert\r\n",
        "title,author\nDune,Frank Herbert",
        "\uFEFFtitle,author\nDune,Frank Herbert\n",
        "title,author\nDune,Frank Herbert\n\n"
    })
    void acceptsCommonFileVariations(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor)
                .containsExactly(tuple("Dune", "Frank Herbert"));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nEmma,Jane Austen\n,Frank Herbert\n",
        "title,author\nEmma,Jane Austen\nDune,\n",
        "title,author\nEmma,Jane Austen\nDune,\"  \"\n",
        "title,author\nEmma,Jane Austen\nDune\n"
    })
    void importsNothingWhenAValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "title,author\nEmma,Jane Austen\nDune,Herbert, Frank\n",
        "title,author\nEmma,Jane Austen\n\"Dune,Frank Herbert\n",
        "title,author\nEmma,Jane Austen\n\"Dune\"x,Frank Herbert\n",
        "Emma,Jane Austen\n",
        "author,title\nJane Austen,Emma\n",
        ""
    })
    void importsNothingFromMalformedCsv(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
