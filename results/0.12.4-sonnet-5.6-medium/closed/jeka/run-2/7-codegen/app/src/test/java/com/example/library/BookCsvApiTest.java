package com.example.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @Test
    void exportsOnlyHeaderWhenEmpty() throws Exception {
        assertEquals("id,title,author,available\r\n", export());
    }

    @Test
    void exportsBooksWithQuotingInUtf8() throws Exception {
        mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Émile, \\\"or\\\"\\nEducation\",\"author\":\"Rousseau\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/books/1/loans").contentType(MediaType.APPLICATION_JSON).content("{\"borrower\":\"Ann\"}"))
                .andExpect(status().isCreated());

        assertEquals("id,title,author,available\r\n1,\"Émile, \"\"or\"\"\nEducation\",Rousseau,false\r\n", export());
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\n\"Émile, \"\"or\"\"\nEducation\",Rousseau\r\nDune,Frank Herbert\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Émile, \"or\"\nEducation"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].author").value("Frank Herbert"));
    }

    @Test
    void importsFileStartingWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\r\nDune,Frank Herbert").andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    // Each content has a valid line before the problem, which must not be imported
    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n ,Herbert\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\n\nEmma,Austen\n",
            "title,author\nDune,Herbert\nEmma\n",
            "title,author\nDune,Herbert\nEmma,Austen,extra\n,Austen\n",
            ""})
    void rejectsMissingValuesWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books")).andExpect(jsonPath("$.length()").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n",
            "author,title\nHerbert,Dune\n",
            "Dune,Herbert\n"})
    void rejectsInvalidContentWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        mvc.perform(get("/books")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rejectsContentThatIsNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1);
        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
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
