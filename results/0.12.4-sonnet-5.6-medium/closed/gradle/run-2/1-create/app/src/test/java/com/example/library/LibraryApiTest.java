package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;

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
// Each test starts with an empty library.
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class LibraryApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void libraryIsEmptyAtStartup() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void createsGetsAndListsBooks() throws Exception {
        ResultActions created = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        long id = idOf(created);

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"));
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"author\":\"A\"}",
            "{\"title\":\"T\"}",
            "{\"title\":\"  \",\"author\":\"A\"}",
            "{\"title\":\"T\",\"author\":\"\"}",
            "{\"title\":null,\"author\":\"A\"}",
            "not json",
            ""
    })
    void rejectsInvalidBook(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
        mvc.perform(get("/books")).andExpect(content().json("[]"));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/999")).andExpect(status().isNotFound());
        postJson("/books/999/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"  \"}", "{\"borrower\":null}", ""})
    void rejectsInvalidBorrower(String body) throws Exception {
        long bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isBadRequest());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void borrowsAndReturnsBook() throws Exception {
        long bookId = createBook();
        String loansUrl = "/books/" + bookId + "/loans";

        ResultActions borrowed = postJson(loansUrl, "{\"borrower\":\"Ann\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false));
        long loanId = idOf(borrowed);

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        postJson(loansUrl, "{\"borrower\":\"Bob\"}").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        // The book can be borrowed again, and the old loan stays returned.
        postJson(loansUrl, "{\"borrower\":\"Bob\"}").andExpect(status().isCreated());
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void returningUnknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsCannotBorrowTheSameBookTwice() throws Exception {
        String loansUrl = "/books/" + createBook() + "/loans";
        int requests = 8;
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> borrow = () -> {
            start.await();
            return postJson(loansUrl, "{\"borrower\":\"Ann\"}").andReturn().getResponse().getStatus();
        };

        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(requests)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                results.add(executor.submit(borrow));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
    }

    private long createBook() throws Exception {
        return idOf(postJson("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}")
                .andExpect(status().isCreated()));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
