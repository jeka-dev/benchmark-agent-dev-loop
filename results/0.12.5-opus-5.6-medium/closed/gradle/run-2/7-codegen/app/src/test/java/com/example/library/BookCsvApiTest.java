package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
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
    void exportsOnlyHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksWithQuotingAndUtf8() throws Exception {
        long plain = books.save(new Book("Les Misérables", "Victor Hugo")).getId();
        Book borrowed = new Book("Eats, Shoots", "The \"Panda\"");
        borrowed.setAvailable(false);
        long quoted = books.save(borrowed).getId();
        long multiline = books.save(new Book("Two\nlines", "東野圭吾")).getId();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain + ",Les Misérables,Victor Hugo,true\r\n"
                + quoted + ",\"Eats, Shoots\",\"The \"\"Panda\"\"\",false\r\n"
                + multiline + ",\"Two\nlines\",東野圭吾,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n\"Eats, \"\"Shoots\"\"\",\"Lynne\nTruss\"\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(2));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Les Misérables"))
                .andExpect(jsonPath("$[0].author").value("Victor Hugo"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Eats, \"Shoots\""))
                .andExpect(jsonPath("$[1].author").value("Lynne\nTruss"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "\uFEFFtitle,author\nDune,Frank Herbert\n"
    })
    void acceptsLineEndingAndByteOrderMarkVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
        assertThat(books.findAll()).extracting(Book::getAuthor).containsExactly("Frank Herbert");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Someone\n",
            "title,author\nDune,Frank Herbert\nEmma,  \n",
            "title,author\nDune,Frank Herbert\nEmma,\"\"\n",
            "title,author\nDune,Frank Herbert\nEmma\n",
            "title,author\n,\n"
    })
    void importsNothingWhenAnyValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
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
    void importsNothingWhenAValueIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType(MediaType.parseMediaType("text/csv"))
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
