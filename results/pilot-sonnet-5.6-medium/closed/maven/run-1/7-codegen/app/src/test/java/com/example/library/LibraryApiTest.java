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
    void createsGetsAndListsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());

        postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        long second = createBook();

        mvc.perform(get("/books/{id}", second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(second));
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Dune"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"title\": \"Dune\"}",
        "{\"author\": \"Frank Herbert\"}",
        "{\"title\": \" \", \"author\": \"Frank Herbert\"}",
        "{\"title\": \"Dune\", \"author\": \"\"}",
        "{\"title\": null, \"author\": \"Frank Herbert\"}",
    })
    void rejectsBlankOrMissingBookValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"title\": []}",
        "not json",
        ""
    })
    void rejectsUnreadableBook(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\": \"Ada\"}").andExpect(status().isNotFound());
    }

    @Test
    void borrowsAndReturnsBook() throws Exception {
        long bookId = createBook();

        String loan = borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        long loanId = ((Number) JsonPath.read(loan, "$.id")).longValue();

        assertAvailable(bookId, false);
        borrow(bookId).andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(true));

        assertAvailable(bookId, true);
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        borrow(bookId).andExpect(status().isCreated());
        // Returning the old loan again must not free the newly borrowed book.
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        assertAvailable(bookId, false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}", "{\"borrower\": null}"})
    void rejectsBlankOrMissingBorrower(String body) throws Exception {
        long bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        assertAvailable(bookId, true);
    }

    @Test
    void rejectsOverlongBorrower() throws Exception {
        long bookId = createBook();

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + "x".repeat(256) + "\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void limitsBorrowerToThreeBooksIgnoringCase() throws Exception {
        long first = createBook();
        String loan = borrow(first, "Ada").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number firstLoan = JsonPath.read(loan, "$.id");
        borrow(createBook(), "ADA").andExpect(status().isCreated());
        borrow(createBook(), "ada").andExpect(status().isCreated());

        long fourth = createBook();
        borrow(fourth, "aDa").andExpect(status().isConflict());
        assertAvailable(fourth, true);
        // The limit is per borrower.
        borrow(createBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourth, "Ada").andExpect(status().isCreated());
        borrow(first, "Ada").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsRespectTheLimit() throws Exception {
        var bookIds = new java.util.concurrent.ConcurrentLinkedQueue<Long>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(createBook());
        }

        List<Integer> statuses = concurrently(
                () -> borrow(bookIds.remove(), "Ada").andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses).filteredOn(status -> status == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowsLendTheBookOnce() throws Exception {
        long bookId = createBook();

        List<Integer> statuses = concurrently(() -> borrow(bookId).andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void concurrentReturnsSucceedOnce() throws Exception {
        long bookId = createBook();
        String loan = borrow(bookId).andReturn().getResponse().getContentAsString();
        Number loanId = JsonPath.read(loan, "$.id");

        List<Integer> statuses = concurrently(
                () -> mvc.perform(post("/loans/{id}/return", loanId)).andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
    }

    private List<Integer> concurrently(Callable<Integer> request) throws Exception {
        int threads = 8;
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(threads)) {
            var futures = IntStream.range(0, threads)
                    .mapToObj(i -> executor.submit(() -> {
                        start.await();
                        return request.call();
                    }))
                    .toList();
            start.countDown();
            var results = new java.util.ArrayList<Integer>();
            for (var future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    private long createBook() throws Exception {
        String book = postJson("/books", """
                {"title": "Emma", "author": "Jane Austen"}""")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(book, "$.id")).longValue();
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Ada");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private void assertAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
