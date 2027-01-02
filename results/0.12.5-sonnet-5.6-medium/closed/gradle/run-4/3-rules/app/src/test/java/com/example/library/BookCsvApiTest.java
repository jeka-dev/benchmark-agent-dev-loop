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
import org.springframework.data.domain.Sort;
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
    void exportsBooksWithQuotingInUtf8() throws Exception {
        Book first = books.save(new Book("Emma, a novel", "Jane \"J\" Austen"));
        Book second = books.save(new Book("Two\nlines", "Gabriel García Márquez"));

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + first.getId() + ",\"Emma, a novel\",\"Jane \"\"J\"\" Austen\",true\r\n"
                + second.getId() + ",\"Two\nlines\",Gabriel García Márquez,true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String eol) throws Exception {
        String csv = "title,author" + eol
                + "\"Emma, a novel\",\"Jane \"\"J\"\" Austen\"" + eol
                + "\"Two\nlines\",Gabriel García Márquez" + eol;

        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Emma, a novel", "Jane \"J\" Austen", true),
                        tuple("Two\nlines", "Gabriel García Márquez", true));
    }

    @Test
    void acceptsAByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Herbert")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n"
    })
    void importsNothingFromAnInvalidFile(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

@ParameterizedTest
@ValueSource(strings = {
        "",
        "title,author\nDune,Herbert\n ,Austen\n",
        "title,author\nDune,Herbert\nEmma,\n",
        "title,author\nDune,Herbert\n\nEmma,Austen\n",
        "title,author\nDune,Herbert\nEmma\n",
        "title,author\nDune,Herbert,extra\nEmma,\n"
})
void importsNothingWhenAValueIsMissingOrBlank(String csv) throws Exception {
    importCsv(csv).andExpect(status().isUnprocessableContent());

    assertThat(books.count()).isZero();
}

@Test
void rejectsTextThatIsNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nEmma,Bront\u00eb\n".getBytes(StandardCharsets.ISO_8859_1);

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

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
