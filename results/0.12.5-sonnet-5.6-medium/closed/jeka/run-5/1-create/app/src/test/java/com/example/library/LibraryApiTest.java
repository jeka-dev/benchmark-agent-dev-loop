package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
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
class LibraryApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    void libraryIsEmptyAtStartup() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void createsAndReadsBooks() throws Exception {
        postJson("/books", "{\"title\":\"Dune\",\"author\":\"Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        int id = createBook();

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
        mvc.perform(get("/books/999")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\":\"Dune\"}",
            "{\"author\":\"Herbert\"}",
            "{\"title\":\" \",\"author\":\"Herbert\"}",
            "{\"title\":\"Dune\",\"author\":\"\"}",
            "not json",
            ""})
    void rejectsInvalidBooks(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"\"}", "{\"borrower\":\"  \"}", ""})
    void rejectsInvalidBorrowers(String body) throws Exception {
        int bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTooLongValues() throws Exception {
        String tooLong = "a".repeat(256);

        postJson("/books", "{\"title\":\"" + tooLong + "\",\"author\":\"x\"}").andExpect(status().isBadRequest());
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        int bookId = createBook();

        String loan = borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        int loanId = JsonPath.read(loan, "$.id");

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        borrow(bookId).andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.returned").value(true));

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        borrow(bookId).andExpect(status().isCreated());
    }

    @Test
    void unknownBookOrLoanIsNotFound() throws Exception {
        borrow(999).andExpect(status().isNotFound());
        mvc.perform(post("/loans/999/return")).andExpect(status().isNotFound());
    }

    @Test
    void lendsABookOnlyOnceUnderConcurrency() throws Exception {
        int bookId = createBook();
        Callable<Integer> attempt = () -> borrow(bookId).andReturn().getResponse().getStatus();
        List<Integer> statuses = new ArrayList<>();

        try (var executor = Executors.newFixedThreadPool(8)) {
            for (var result : executor.invokeAll(java.util.Collections.nCopies(8, attempt))) {
                statuses.add(result.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
    }

    private int createBook() throws Exception {
        String book = postJson("/books", "{\"title\":\"Emma\",\"author\":\"Austen\"}")
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(book, "$.id");
    }

    private ResultActions borrow(int bookId) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ada\"}");
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
