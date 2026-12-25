package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;

/** Pins the exact JSON of every response: a missing or an additional property fails. */
@SpringBootTest
@AutoConfigureMockMvc
class JsonContractTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Test
    void responsesHaveExactlyTheContractProperties() throws Exception {
        loans.deleteAll();
        books.deleteAll();

        ResultActions created = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Herbert\"}");
        long bookId = idOf(created);
        String book = "{\"id\":" + bookId + ",\"title\":\"Dune\",\"author\":\"Herbert\",\"available\":true}";
        created.andExpect(status().isCreated()).andExpect(exactly(book));
        mvc.perform(get("/books/{id}", bookId)).andExpect(status().isOk()).andExpect(exactly(book));
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(exactly("[" + book + "]"));

        ResultActions borrowed = postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ann\"}");
        long loanId = idOf(borrowed);
        String loan = "{\"id\":" + loanId + ",\"bookId\":" + bookId + ",\"borrower\":\"Ann\",\"returned\":";
        borrowed.andExpect(status().isCreated()).andExpect(exactly(loan + "false}"));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk()).andExpect(exactly(loan + "true}"));
    }

    private static ResultMatcher exactly(String json) {
        return content().json(json, JsonCompareMode.STRICT);
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long idOf(ResultActions result) throws Exception {
        String json = result.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
