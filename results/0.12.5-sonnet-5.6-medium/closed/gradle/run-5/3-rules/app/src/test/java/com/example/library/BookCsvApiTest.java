package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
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
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksWithQuotingAndUtf8() throws Exception {
        Book first = books.save(new Book("Crime, and Punishment", "Fyodor \"F.\" Dostoevsky"));
        Book second = new Book("Two\nlines", "Émile Zola 📚");
        second.setAvailable(false);
        books.save(second);

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + first.getId() + ",\"Crime, and Punishment\",\"Fyodor \"\"F.\"\" Dostoevsky\",true\r\n"
                + second.getId() + ",\"Two\nlines\",Émile Zola 📚,false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\n\"Crime, and Punishment\",\"Fyodor \"\"F.\"\" Dostoevsky\"\r\n"
                + "\"Two\nlines\",Émile Zola\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Crime, and Punishment"))
                .andExpect(jsonPath("$[0].author").value("Fyodor \"F.\" Dostoevsky"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Two\nlines"))
                .andExpect(jsonPath("$[1].author").value("Émile Zola"));
    }

    @Test
    void acceptsByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void importsNothingFromInvalidFiles(String body) throws Exception {
        importCsv(body).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Nobody\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenAValueIsMissingOrBlank(String body) throws Exception {
        importCsv(body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsBodyThatIsNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nGerminal,Émile Zola\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String body) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(body.getBytes(StandardCharsets.UTF_8)));
    }
}
