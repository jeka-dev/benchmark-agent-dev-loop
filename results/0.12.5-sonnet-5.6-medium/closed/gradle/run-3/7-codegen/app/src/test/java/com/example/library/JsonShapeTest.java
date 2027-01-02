package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;

/** Pins the exact JSON of each successful response: no missing and no extra fields. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class JsonShapeTest {

    @Autowired
    MockMvc mvc;

    private static ResultMatcher exactly(String json) {
        return content().json(json, JsonCompareMode.STRICT);
    }

    @Test
    void responsesHaveExactlyTheContractFields() throws Exception {
        String book = """
                {"id": 1, "title": "Dune", "author": "Herbert", "available": true}""";

        mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON).content("""
                        {"title": "Dune", "author": "Herbert"}"""))
                .andExpect(status().isCreated())
                .andExpect(exactly(book));
        mvc.perform(get("/books/1")).andExpect(exactly(book));
        mvc.perform(get("/books")).andExpect(exactly("[" + book + "]"));
        mvc.perform(post("/books/1/loans").contentType(MediaType.APPLICATION_JSON).content("""
                        {"borrower": "Ada"}"""))
                .andExpect(status().isCreated())
                .andExpect(exactly("""
                        {"id": 1, "bookId": 1, "borrower": "Ada", "returned": false}"""));
        mvc.perform(post("/loans/1/return"))
                .andExpect(status().isOk())
                .andExpect(exactly("""
                        {"id": 1, "bookId": 1, "borrower": "Ada", "returned": true}"""));
    }
}
