package com.example.library;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
        assertEquals("id,title,author,available\r\n", export());
    }

    @Test
    void exportsBooksWithQuotingAndUtf8() throws Exception {
        Book first = books.save(new Book("Crime, and \"Punishment\"", "Dostoïevski"));
        Book second = new Book("Two\nlines", "村上");
        second.setAvailable(false);
        books.save(second);

        assertEquals("id,title,author,available\r\n"
                + first.getId() + ",\"Crime, and \"\"Punishment\"\"\",Dostoïevski,true\r\n"
                + second.getId() + ",\"Two\nlines\",村上,false\r\n", export());
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\n\"Crime, and \"\"Punishment\"\"\",Dostoïevski\r\n\"Two\nlines\",村上\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Crime, and \"Punishment\""))
                .andExpect(jsonPath("$[0].author").value("Dostoïevski"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Two\nlines"))
                .andExpect(jsonPath("$[1].author").value("村上"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"title,author\nDune,Herbert", "\uFEFFtitle,author\r\nDune,Herbert\r\n"})
    void acceptsMissingFinalNewlineAndByteOrderMark(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromAHeaderAlone() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n ,Austen\n",
            "title,author\nDune,Herbert\nEmma,\"\"\n",
            "title,author\nDune,Herbert\nEmma\n",
            "title,author\nDune,Herbert\n\nEmma,Austen\n",
            "title,author\nEmma,Austen,extra\n,Herbert\n"
    })
    void importsNothingWhenAValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n",
            "author,title\nHerbert,Dune\n",
            "Dune,Herbert\n",
            ""
    })
    void importsNothingFromInvalidCsv(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void rejectsBytesThatAreNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nÉmile,Zola\n".getBytes(StandardCharsets.ISO_8859_1);
        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        // The same bytes are fine when their charset is declared
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1").content(latin1))
                .andExpect(status().isCreated());
        assertEquals("Émile", books.findAll().getFirst().getTitle());
    }

    @Test
    void rejectsOtherContentTypes() throws Exception {
        mvc.perform(post("/books/import").contentType("text/plain").content("title,author\nDune,Herbert\n"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
