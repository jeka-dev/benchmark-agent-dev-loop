package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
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
    private MockMvc mvc;

    @Test
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void importsAndExportsSpecialValuesUnchanged() throws Exception {
        importCsv("""
                title,author
                "Eats, Shoots & Leaves",Lynne Truss
                "The ""Good"" Book","Line
                Break"
                Les Misérables,Victor Hugo
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(3));
        mvc.perform(post("/books/1/loans").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"borrower\":\"Ada\"}"))
                .andExpect(status().isCreated());

        String csv = export();

        assertThat(csv).startsWith("id,title,author,available\r\n")
                .contains("\"Eats, Shoots & Leaves\"")
                .contains("\"The \"\"Good\"\" Book\"");
        List<CSVRecord> records = CSVFormat.RFC4180.parse(new StringReader(csv)).getRecords();
        assertThat(records).extracting(CSVRecord::toList).containsExactly(
                List.of("id", "title", "author", "available"),
                List.of("1", "Eats, Shoots & Leaves", "Lynne Truss", "false"),
                List.of("2", "The \"Good\" Book", "Line\nBreak", "true"),
                List.of("3", "Les Misérables", "Victor Hugo", "true"));
    }

    @Test
    void acceptsByteOrderMarkCrlfAndMissingFinalNewline() throws Exception {
        importCsv("\uFEFFtitle,author\r\nDune,Frank Herbert\r\nEmma,Jane Austen")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));
    }

    @Test
    void importsNothingFromAHeaderOnlyFile() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\n\nEmma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsMissingOrBlankValuesWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books")).andExpect(jsonPath("$").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void rejectsInvalidFilesWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        mvc.perform(get("/books")).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void rejectsBodyThatIsNotValidUtf8() throws Exception {
        byte[] latin1 = "title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
