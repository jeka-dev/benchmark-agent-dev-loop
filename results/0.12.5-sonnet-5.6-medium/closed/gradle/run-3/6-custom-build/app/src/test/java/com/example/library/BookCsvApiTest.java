package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class BookCsvApiTest {

    @Autowired
    MockMvc mvc;

    private ResultActions importCsv(byte[] body) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(body));
    }

    private ResultActions importCsv(String body) throws Exception {
        return importCsv(body.getBytes(StandardCharsets.UTF_8));
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private void assertNoBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportQuotesSpecialValuesAndKeepsNonAsciiText() throws Exception {
        mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON).content("""
                {"title": "Say \\"hi\\", twice", "author": "Émile\\nZola"}"""))
                .andExpect(status().isCreated());

        assertThat(export()).isEqualTo(
                "id,title,author,available\r\n1,\"Say \"\"hi\"\", twice\",\"Émile\nZola\",true\r\n");
    }

    @Test
    void exportShowsLoanedBooksAsUnavailable() throws Exception {
        importCsv("title,author\nDune,Herbert\n").andExpect(status().isCreated());
        mvc.perform(post("/books/1/loans").contentType(MediaType.APPLICATION_JSON)
                .content("{\"borrower\": \"Ada\"}")).andExpect(status().isCreated());

        assertThat(export()).endsWith("1,Dune,Herbert,false\r\n");
    }

    @Test
    void importsQuotedValues() throws Exception {
        importCsv("\uFEFFtitle,author\r\n\"Say \"\"hi\"\", twice\",\"Émile\nZola\"\r\nDune,Herbert\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$[0].title").value("Say \"hi\", twice"))
                .andExpect(jsonPath("$[0].author").value("Émile\nZola"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Dune"));
    }

    @Test
    void importsNothingFromHeaderOnlyFile() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
        assertNoBooks();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "title,author\nDune,Herbert\n ,Someone\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\nEmma\n"
    })
    void rejectsMissingOrBlankValuesWithoutImportingAnything(String body) throws Exception {
        importCsv(body).andExpect(status().isUnprocessableContent());
        assertNoBooks();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n"
    })
    void rejectsMalformedFileWithoutImportingAnything(String body) throws Exception {
        importCsv(body).andExpect(status().isBadRequest());
        assertNoBooks();
    }

    @Test
    void rejectsInvalidUtf8() throws Exception {
        importCsv("title,author\nCafé,X\n".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());
        assertNoBooks();
    }
}
