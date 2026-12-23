package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Not transactional: each request commits, as it does in production. */
@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiTest {

    private static final long UNKNOWN_ID = 999_999;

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
    void listIsEmptyWithoutBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", JsonCompareMode.STRICT));
    }

    @Test
    void createsBook() throws Exception {
        ResultActions result = postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated());

        result.andExpect(content().json("""
                {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}"""
                .formatted(idOf(result)), JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}"
    })
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void missingValueTakesPrecedenceOverTooLongValue() throws Exception {
        postJson("/books", """
                {"title": "%s", "author": " "}""".formatted("x".repeat(256)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", """
                {"title": "%s", "author": "A"}""".formatted("x".repeat(256)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsBooks() throws Exception {
        long dune = createBook("Dune", "Frank Herbert");
        long emma = createBook("Emma", "Jane Austen");
        borrow(emma, "Alice");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true},
                         {"id": %d, "title": "Emma", "author": "Jane Austen", "available": false}]"""
                        .formatted(dune, emma), JsonCompareMode.STRICT));
    }

    @Test
    void getsBook() throws Exception {
        long id = createBook("Dune", "Frank Herbert");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}"""
                        .formatted(id), JsonCompareMode.STRICT));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        ResultActions result = borrow(bookId, "Alice").andExpect(status().isCreated());

        result.andExpect(content().json("""
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": false}"""
                .formatted(idOf(result), bookId), JsonCompareMode.STRICT));
        assertAvailable(bookId, false);
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice");

        borrow(bookId, "Bob").andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        assertAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = idOf(borrow(bookId, "Alice"));

        returnLoan(loanId)
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "bookId": %d, "borrower": "Alice", "returned": true}"""
                        .formatted(loanId, bookId), JsonCompareMode.STRICT));

        assertAvailable(bookId, true);
        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningOldLoanAgainDoesNotFreeBookOnNewLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = idOf(borrow(bookId, "Alice"));
        returnLoan(loanId);
        borrow(bookId, "Bob");

        returnLoan(loanId).andExpect(status().isConflict());

        assertAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        returnLoan(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfManyConcurrentBorrowersAndReturnersSucceeds() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        List<Integer> borrowed = concurrently(Collections.nCopies(8, () -> statusOf(borrow(bookId, "Alice"))));
        assertThat(borrowed).containsOnlyOnce(201).containsOnly(201, 409);

        long loanId = loans.findAll().getFirst().getId();
        List<Integer> returned = concurrently(Collections.nCopies(8, () -> statusOf(returnLoan(loanId))));
        assertThat(returned).containsOnlyOnce(200).containsOnly(200, 409);
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooksOnLoan() throws Exception {
        borrow(createBook("Book 1", "A"), "Zoé").andExpect(status().isCreated());
        borrow(createBook("Book 2", "A"), "ZOÉ").andExpect(status().isCreated());
        long loanId = idOf(borrow(createBook("Book 3", "A"), "zoé").andExpect(status().isCreated()));
        long fourth = createBook("Book 4", "A");

        borrow(fourth, "zOÉ").andExpect(status().isConflict());
        assertAvailable(fourth, true);
        assertThat(loans.count()).isEqualTo(3);

        returnLoan(loanId).andExpect(status().isOk());
        borrow(fourth, "Zoé").andExpect(status().isCreated());
        borrow(createBook("Book 5", "A"), "Zoé").andExpect(status().isConflict());
    }

    @Test
    void loanLimitAppliesToEachBorrowerSeparately() throws Exception {
        for (int i = 0; i < 3; i++) {
            borrow(createBook("Book " + i, "A"), "Alice").andExpect(status().isCreated());
        }

        borrow(createBook("Dune", "Frank Herbert"), "Bob").andExpect(status().isCreated());
    }

    @Test
    void loanLimitHoldsForConcurrentRequests() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "A");
            String borrower = i % 2 == 0 ? "Alice" : "ALICE";
            requests.add(() -> statusOf(borrow(bookId, borrower)));
        }

        assertThat(concurrently(requests)).containsOnly(201, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void exactlyOneOfSeveralSimultaneousBorrowersGetsTheBook() throws Exception {
        // Many rounds, because a race does not show up every time.
        for (int round = 1; round <= 50; round++) {
            long bookId = createBook("Book " + round, "A");
            List<Callable<Integer>> requests = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                String borrower = "Borrower " + round + "-" + i;
                requests.add(() -> statusOf(borrow(bookId, borrower)));
            }

            assertThat(concurrently(requests)).as("round %d", round)
                    .containsOnlyOnce(201).containsOnly(201, 409);
            assertThat(loans.count()).isEqualTo(round);
        }
    }

    /** Runs each request in its own thread, all released at the same moment. */
    private static List<Integer> concurrently(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        try (var executor = Executors.newFixedThreadPool(requests.size())) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> request : requests) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
            return statuses;
        }
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title, String author) throws Exception {
        return idOf(postJson("/books", """
                {"title": "%s", "author": "%s"}""".formatted(title, author)));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower));
    }

    private ResultActions returnLoan(long loanId) throws Exception {
        return mvc.perform(post("/loans/{id}/return", loanId));
    }

    private void assertAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private static int statusOf(ResultActions result) {
        return result.andReturn().getResponse().getStatus();
    }
}
