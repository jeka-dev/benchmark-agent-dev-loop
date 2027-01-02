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
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BookCsvApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    void exportsHeaderOnlyWhenEmpty() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void importsThenExportsValuesNeedingQuotes() throws Exception {
        String csv = "title,author\r\n"
                + "\"Eats, Shoots & Leaves\",Lynne Truss\r\n"
                + "\"The \"\"Best\"\" Book\",\"Line\nBreak\"\r\n"
                + "Les Misérables,Victor Hugo\r\n";

        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(3));

        String exported = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<CSVRecord> records = CSVFormat.DEFAULT.parse(new StringReader(exported)).getRecords();
        assertThat(records).extracting(CSVRecord::toList).containsExactly(
                List.of("id", "title", "author", "available"),
                List.of("1", "Eats, Shoots & Leaves", "Lynne Truss", "true"),
                List.of("2", "The \"Best\" Book", "Line\nBreak", "true"),
                List.of("3", "Les Misérables", "Victor Hugo", "true"));
        assertThat(exported).contains("\"Eats, Shoots & Leaves\"", "\"The \"\"Best\"\" Book\"");
    }

    @Test
    void exportsBorrowedBookAsUnavailable() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n").andExpect(status().isCreated());
        mvc.perform(post("/books/1/loans").contentType(MediaType.APPLICATION_JSON).content("{\"borrower\":\"Alice\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/books/export"))
                .andExpect(content().string("id,title,author,available\r\n1,Dune,Frank Herbert,false\r\n"));
    }

    @Test
    void acceptsByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n ,Someone\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books")).andExpect(content().json("[]"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void importsNothingWhenMalformed(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        mvc.perform(get("/books")).andExpect(content().json("[]"));
    }

    @Test
    void rejectsContentThatIsNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
