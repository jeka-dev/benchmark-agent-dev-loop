package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void createsListsAndGetsBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        String body = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(body, "$.id");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"title\":\"Dune\"}",
        "{\"author\":\"Frank Herbert\"}",
        "{\"title\":\" \",\"author\":\"Frank Herbert\"}",
        "{\"title\":\"Dune\",\"author\":\"\"}",
        "{\"title\":null,\"author\":null}",
        "null",
        ""
    })
    void rejectsMissingBookValues(String json) throws Exception {
        postJson("/books", json).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "{\"title\":", "[]"})
    void rejectsMalformedBook(String json) throws Exception {
        postJson("/books", json).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        postJson("/books", "{\"title\":\"" + "x".repeat(256) + "\",\"author\":\"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"\"}", "{\"borrower\":\"  \"}", "{\"borrower\":null}", ""})
    void rejectsMissingBorrower(String json) throws Exception {
        long bookId = newBook();

        postJson("/books/" + bookId + "/loans", json).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        long bookId = newBook();
        String loansUrl = "/books/" + bookId + "/loans";

        String body = postJson(loansUrl, "{\"borrower\":\"Ann\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        int loanId = JsonPath.read(body, "$.id");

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
        postJson(loansUrl, "{\"borrower\":\"Bob\"}").andExpect(status().isCreated());
    }

    @Test
    void onlyOneOfManyConcurrentBorrowsSucceeds() throws Exception {
        long bookId = newBook();

        List<Integer> statuses = concurrently(8, () ->
                postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ann\"}")
                        .andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void onlyOneOfManyConcurrentReturnsSucceeds() throws Exception {
        long bookId = newBook();
        String body = postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ann\"}")
                .andReturn().getResponse().getContentAsString();
        int loanId = JsonPath.read(body, "$.id");

        List<Integer> statuses = concurrently(8, () ->
                mvc.perform(post("/loans/{id}/return", loanId)).andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
    }

    @Test
    void limitsABorrowerToThreeBooksIgnoringCase() throws Exception {
        int first = borrow(newBook(), "Zoë");
        borrow(newBook(), "ZOË");
        borrow(newBook(), "zoë");
        long fourth = newBook();

        postJson("/books/" + fourth + "/loans", "{\"borrower\":\"zOë\"}").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(newBook(), "Bob");

        mvc.perform(post("/loans/{id}/return", first)).andExpect(status().isOk());
        borrow(fourth, "Zoë");
        postJson("/books/" + newBook() + "/loans", "{\"borrower\":\"Zoë\"}").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsCannotExceedTheLimit() throws Exception {
        var ids = new java.util.concurrent.ConcurrentLinkedQueue<Long>();
        for (int i = 0; i < 8; i++) {
            ids.add(newBook());
        }

        List<Integer> statuses = concurrently(8, () ->
                postJson("/books/" + ids.remove() + "/loans", "{\"borrower\":\"Ann\"}")
                        .andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnly(201, 409).filteredOn(code -> code == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    private int borrow(long bookId, String borrower) throws Exception {
        String body = postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private long newBook() throws Exception {
        String body = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static <T> List<T> concurrently(int count, Callable<T> task) throws Exception {
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(count)) {
            var futures = IntStream.range(0, count)
                    .mapToObj(i -> executor.submit(() -> {
                        start.await();
                        return task.call();
                    }))
                    .toList();
            start.countDown();
            var results = new java.util.ArrayList<T>();
            for (var future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }
}
