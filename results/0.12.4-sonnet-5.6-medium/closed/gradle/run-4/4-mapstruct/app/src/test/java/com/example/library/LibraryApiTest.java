package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class LibraryApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void libraryIsEmptyAtStartup() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void createsListsAndReadsBooks() throws Exception {
        postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        int second = createBook();

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Dune"));
        mvc.perform(get("/books/{id}", second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(second));
    }

    @Test
    void returnsExactlyTheContractFields() throws Exception {
        String book = "{\"id\":1,\"title\":\"Emma\",\"author\":\"Jane Austen\",\"available\":true}";
        postJson("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}")
                .andExpect(content().json(book, JsonCompareMode.STRICT));
        mvc.perform(get("/books/1")).andExpect(content().json(book, JsonCompareMode.STRICT));
        mvc.perform(get("/books")).andExpect(content().json("[" + book + "]", JsonCompareMode.STRICT));

        postJson("/books/1/loans", "{\"borrower\":\"Ada\"}").andExpect(content().json(
                "{\"id\":1,\"bookId\":1,\"borrower\":\"Ada\",\"returned\":false}", JsonCompareMode.STRICT));
        mvc.perform(post("/loans/1/return")).andExpect(content().json(
                "{\"id\":1,\"bookId\":1,\"borrower\":\"Ada\",\"returned\":true}", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\":\"Dune\"}",
            "{\"author\":\"Frank Herbert\"}",
            "{\"title\":null,\"author\":\"Frank Herbert\"}",
            "{\"title\":\"  \",\"author\":\"Frank Herbert\"}",
            "{\"title\":\"Dune\",\"author\":\"\"}",
            "null",
            ""
    })
    void rejectsMissingOrBlankBookValues(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books")).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        postJson("/books", "{\"title\":\"" + "a".repeat(256) + "\",\"author\":\"x\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/999")).andExpect(status().isNotFound());
        postJson("/books/999/loans", "{\"borrower\":\"Ada\"}").andExpect(status().isNotFound());
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        int bookId = createBook();

        String loan = postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ada\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        int loanId = JsonPath.read(loan, "$.id");
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Bob\"}").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Bob\"}").andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"\"}", "{\"borrower\":\"   \"}", ""})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        int bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowsProduceASingleLoan() throws Exception {
        String url = "/books/" + createBook() + "/loans";
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(threads)) {
            List<Future<Integer>> results = IntStream.range(0, threads)
                    .mapToObj(i -> executor.submit(() -> {
                        start.await();
                        return postJson(url, "{\"borrower\":\"Ada\"}").andReturn().getResponse().getStatus();
                    }))
                    .toList();
            start.countDown();

            List<Integer> statuses = new java.util.ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        }
    }

    @Test
    void limitsABorrowerToThreeBooksIgnoringCase() throws Exception {
        int first = borrow(createBook(), "Ada").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString().transform(loan -> JsonPath.read(loan, "$.id"));
        borrow(createBook(), "ADA").andExpect(status().isCreated());
        borrow(createBook(), "ada").andExpect(status().isCreated());
        int fourth = createBook();

        borrow(fourth, "aDa").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(fourth, "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", first)).andExpect(status().isOk());
        borrow(createBook(), "Ada").andExpect(status().isCreated());
        borrow(createBook(), "Ada").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsByOneBorrowerStayWithinTheLimit() throws Exception {
        int threads = 12;
        List<Integer> bookIds = new java.util.ArrayList<>();
        for (int i = 0; i < threads; i++) {
            bookIds.add(createBook());
        }
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(threads)) {
            List<Future<Integer>> results = bookIds.stream()
                    .map(bookId -> executor.submit(() -> {
                        start.await();
                        return borrow(bookId, "Ada").andReturn().getResponse().getStatus();
                    }))
                    .toList();
            start.countDown();

            List<Integer> statuses = new java.util.ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).filteredOn(s -> s == 201).hasSize(3);
            assertThat(statuses).filteredOn(s -> s == 409).hasSize(threads - 3);
        }
    }

    private ResultActions borrow(int bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private int createBook() throws Exception {
        String book = postJson("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(book, "$.id");
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
