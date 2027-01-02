package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void createsListsAndGetsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());

        ResultActions created = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        long id = idOf(created);

        mvc.perform(get("/books/{id}", id)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\":\"Dune\"}",
            "{\"author\":\"Herbert\"}",
            "{\"title\":\" \",\"author\":\"Herbert\"}",
            "{\"title\":\"Dune\",\"author\":\"\"}"
    })
    void rejectsInvalidBook(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":null}", "{\"borrower\":\"  \"}"})
    void rejectsInvalidBorrower(String body) throws Exception {
        postJson("/books/" + createBook() + "/loans", body).andExpect(status().isUnprocessableContent());
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        long bookId = createBook();
        String loanUrl = "/books/" + bookId + "/loans";

        ResultActions borrowed = postJson(loanUrl, "{\"borrower\":\"Ada\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(false));
        long loanId = idOf(borrowed);

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        postJson(loanUrl, "{\"borrower\":\"Bob\"}").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.returned").value(true));

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        postJson(loanUrl, "{\"borrower\":\"Bob\"}").andExpect(status().isCreated());
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\":\"Ada\"}").andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfConcurrentBorrowsSucceeds() throws Exception {
        String loanUrl = "/books/" + createBook() + "/loans";
        int clients = 8;
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(clients)) {
            List<Future<Integer>> results = IntStream.range(0, clients)
                    .mapToObj(i -> executor.submit(() -> {
                        start.await();
                        return postJson(loanUrl, "{\"borrower\":\"Ada\"}").andReturn().getResponse().getStatus();
                    }))
                    .toList();
            start.countDown();

            List<Integer> statuses = new java.util.ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        }
        assertThat(loans.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not json"})
    void rejectsUnreadableBody(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTooLongValuesAsBadRequests() throws Exception {
        String tooLong = "x".repeat(256);

        postJson("/books", "{\"title\":\"" + tooLong + "\",\"author\":\"Herbert\"}")
                .andExpect(status().isBadRequest());
        postJson("/books/" + createBook() + "/loans", "{\"borrower\":\"" + tooLong + "\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void limitsABorrowerToThreeBooksIgnoringCase() throws Exception {
        long firstLoan = idOf(borrow(createBook(), "Zoé").andExpect(status().isCreated()));
        borrow(createBook(), "ZOÉ").andExpect(status().isCreated());
        borrow(createBook(), "zoé").andExpect(status().isCreated());
        long fourth = createBook();

        borrow(fourth, "zOé").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        assertThat(loans.count()).isEqualTo(3);
        borrow(createBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourth, "Zoé").andExpect(status().isCreated());
        borrow(createBook(), "Zoé").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsCannotExceedTheLimit() throws Exception {
        List<Long> bookIds = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(createBook());
        }
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(bookIds.size())) {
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
            assertThat(statuses).containsOnly(201, 409).filteredOn(s -> s == 201).hasSize(3);
        }
        assertThat(loans.count()).isEqualTo(3);
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private long createBook() throws Exception {
        return idOf(postJson("/books", "{\"title\":\"Dune\",\"author\":\"Herbert\"}"));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(APPLICATION_JSON).content(body));
    }

    private static long idOf(ResultActions result) throws Exception {
        String json = result.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
