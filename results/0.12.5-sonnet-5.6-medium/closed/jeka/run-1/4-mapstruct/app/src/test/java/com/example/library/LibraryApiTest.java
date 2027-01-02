package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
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
                .andExpect(content().json("[]"));
    }

    @Test
    void createsAndReadsBooks() throws Exception {
        int id = createBook();

        mvc.perform(get("/books/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\":\"Dune\"}",
            "{\"author\":\"Frank Herbert\"}",
            "{\"title\":\" \",\"author\":\"Frank Herbert\"}",
            "{\"title\":\"Dune\",\"author\":\"\"}"
    })
    void rejectsInvalidBook(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":null}", "{\"borrower\":\"  \"}"})
    void rejectsInvalidBorrower(String body) throws Exception {
        int id = createBook();

        postJson("/books/" + id + "/loans", body).andExpect(status().isUnprocessableContent());
    }

    @Test
    void borrowsAndReturnsBook() throws Exception {
        int bookId = createBook();
        String loan = borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        int loanId = JsonPath.read(loan, "$.id");

        mvc.perform(get("/books/" + bookId)).andExpect(jsonPath("$.available").value(false));
        borrow(bookId).andExpect(status().isConflict());

        mvc.perform(post("/loans/" + loanId + "/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/" + bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/" + loanId + "/return")).andExpect(status().isConflict());

        borrow(bookId).andExpect(status().isCreated());
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/999")).andExpect(status().isNotFound());
        borrow(999).andExpect(status().isNotFound());
        mvc.perform(post("/loans/999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsLendBookOnlyOnce() throws Exception {
        for (int round = 0; round < 20; round++) {
            String borrower = "Borrower " + round;
            int bookId = createBook();
            CountDownLatch start = new CountDownLatch(1);
            Callable<Integer> attempt = () -> {
                start.await();
                return borrow(bookId, borrower).andReturn().getResponse().getStatus();
            };
            try (var executor = Executors.newFixedThreadPool(8)) {
                var futures = IntStream.range(0, 8).mapToObj(i -> executor.submit(attempt)).toList();
                start.countDown();
                List<Integer> statuses = new ArrayList<>();
                for (var future : futures) {
                    statuses.add(future.get());
                }
                assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
            }
        }
    }

    @Test
    void rejectsUnreadableJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void limitsBooksOnLoanPerBorrowerIgnoringCase() throws Exception {
        int first = createBook();
        String loan = borrow(first, "Alice").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int loanId = JsonPath.read(loan, "$.id");
        borrow(createBook(), "ALICE").andExpect(status().isCreated());
        borrow(createBook(), "alice").andExpect(status().isCreated());
        int fourth = createBook();

        borrow(fourth, "aLiCe").andExpect(status().isConflict());
        mvc.perform(get("/books/" + fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(fourth, "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/" + loanId + "/return")).andExpect(status().isOk());
        borrow(first, "Alice").andExpect(status().isCreated());
        borrow(createBook(), "Alice").andExpect(status().isConflict());
    }

    @Test
    void concurrentRequestsCannotExceedBorrowerLimit() throws Exception {
        for (int round = 0; round < 20; round++) {
            String borrower = "Borrower " + round;
            CountDownLatch start = new CountDownLatch(1);
            try (var executor = Executors.newFixedThreadPool(8)) {
                List<Future<Integer>> futures = new ArrayList<>();
                for (int i = 0; i < 8; i++) {
                    int bookId = createBook();
                    futures.add(executor.submit(() -> {
                        start.await();
                        return borrow(bookId, borrower).andReturn().getResponse().getStatus();
                    }));
                }
                start.countDown();
                List<Integer> statuses = new ArrayList<>();
                for (var future : futures) {
                    statuses.add(future.get());
                }
                assertThat(statuses).containsOnly(201, 409).filteredOn(status -> status == 201).hasSize(3);
            }
        }
    }

    private int createBook() throws Exception {
        String book = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.available").value(true))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(book, "$.id");
    }

    private ResultActions borrow(int bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private ResultActions borrow(int bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
