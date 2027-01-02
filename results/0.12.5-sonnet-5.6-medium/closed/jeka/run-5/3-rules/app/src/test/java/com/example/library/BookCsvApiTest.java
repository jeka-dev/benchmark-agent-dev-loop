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
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BookCsvApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksWithQuotingInUtf8() throws Exception {
        importCsv("title,author\n\"Crime, and\",\"The \"\"Great\"\"\"\n\"Two\nlines\",Émile Zola 中\n")
                .andExpect(status().isCreated());
        mvc.perform(post("/books/1/loans").contentType(MediaType.APPLICATION_JSON).content("{\"borrower\":\"Ada\"}"))
                .andExpect(status().isCreated());

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + "1,\"Crime, and\",\"The \"\"Great\"\"\",false\r\n"
                + "2,\"Two\nlines\",Émile Zola 中,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\nDune,Herbert\r\nEmma,Austen\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].author").value("Austen"))
                .andExpect(jsonPath("$[1].available").value(true));
    }

    @Test
    void importsAFileStartingWithAByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Herbert").andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void honoursTheDeclaredCharset() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nGerminal,Émile".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());

        mvc.perform(get("/books/1")).andExpect(jsonPath("$.author").value("Émile"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n,Austen\n",
            "title,author\nDune,Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Herbert\n\nEmma,Austen\n",
            "title,author\nDune,Herbert\nEmma\n",
            "title,author\nEmma,Austen,extra\nDune,\n"})
    void importsNothingWhenAValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books")).andExpect(content().json("[]"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n",
            "Dune,Herbert\n",
            ""})
    void importsNothingFromAnInvalidFile(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        mvc.perform(get("/books")).andExpect(content().json("[]"));
    }

    @Test
    void rejectsAnotherContentType() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.TEXT_PLAIN).content("title,author\n"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
