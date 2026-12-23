package org.example.library;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks the HTTP contract through the whole application, down to the database. */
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
    void createsBook() throws Exception {
        postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\"}",
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "{\"title\": \"\", \"author\": \"LONG\"}"})
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body.replace("LONG", "x".repeat(256))).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"Frank Herbert\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsNoBookWhenEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listsBooks() throws Exception {
        createBook("Dune");
        createBook("Emma");
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", contains("Dune", "Emma")));
    }

    @Test
    void getsBook() throws Exception {
        long id = createBook("Dune");
        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune");
        postJson("/books/" + bookId + "/loans", """
                {"borrower": "Alice"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));
        expectAvailable(bookId, false);
    }

    @Test
    void cannotBorrowBookOnLoan() throws Exception {
        long bookId = createBook("Dune");
        borrow(bookId);
        postJson("/books/" + bookId + "/loans", """
                {"borrower": "Bob"}""")
                .andExpect(status().isConflict());
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", """
                {"borrower": "Alice"}""")
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}", "{\"borrower\": null}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune");
        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        expectAvailable(bookId, true);
    }

    @Test
    void returnsLoanThenBookCanBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune");
        long loanId = borrow(bookId);
        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));
        expectAvailable(bookId, true);
        borrow(bookId);
    }

    @Test
    void cannotReturnLoanTwice() throws Exception {
        long bookId = createBook("Dune");
        long firstLoan = borrow(bookId);
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(bookId);

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isConflict());
        expectAvailable(bookId, false); // still held by the second loan
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowerCannotHaveMoreThanThreeLoans() throws Exception {
        long firstLoan = borrow(createBook("Dune"), "Alice");
        borrow(createBook("Emma"), "ALICE");
        borrow(createBook("Ulysses"), "alice");
        long fourthBook = createBook("Hamlet");

        tryToBorrow(fourthBook, "aLiCe").andExpect(status().isConflict());
        expectAvailable(fourthBook, true);

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourthBook, "Alice");
        tryToBorrow(createBook("Macbeth"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void loanLimitIsPerBorrower() throws Exception {
        for (String title : List.of("Dune", "Emma", "Ulysses")) {
            borrow(createBook(title), "Alice");
        }
        borrow(createBook("Hamlet"), "Bob");
    }

    @Test
    void unknownBookIsNotFoundEvenWhenLoanLimitIsReached() throws Exception {
        for (String title : List.of("Dune", "Emma", "Ulysses")) {
            borrow(createBook(title), "Alice");
        }
        tryToBorrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsCannotExceedLoanLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            long bookId = createBook("Book " + i);
            requests.add(() -> tryToBorrow(bookId, "Alice").andReturn().getResponse().getStatus());
        }
        assertThat(runConcurrently(requests))
                .containsOnly(201, 409)
                .filteredOn(status -> status == 201).hasSize(3);
    }

    @RepeatedTest(30)
    void onlyOneConcurrentRequestBorrowsABook() throws Exception {
        long bookId = createBook("Dune");

        assertThat(runConcurrently(borrowRequests(bookId, 12)))
                .containsOnly(201, 409)
                .filteredOn(status -> status == 201).hasSize(1);
        assertThat(loans.count()).isEqualTo(1);
        expectAvailable(bookId, false);
    }

    @RepeatedTest(30)
    void atMostOneConcurrentRequestBorrowsABookBeingReturned() throws Exception {
        long bookId = createBook("Dune");
        long loanId = borrow(bookId);
        List<Callable<Integer>> requests = borrowRequests(bookId, 11);
        requests.addFirst(() -> mvc.perform(post("/loans/{id}/return", loanId)).andReturn().getResponse().getStatus());

        List<Integer> statuses = runConcurrently(requests);

        assertThat(statuses.getFirst()).isEqualTo(200);
        List<Integer> borrowStatuses = statuses.subList(1, statuses.size());
        assertThat(borrowStatuses).isSubsetOf(201, 409);
        // none succeeds if the book is returned after all of them
        int borrowed = Collections.frequency(borrowStatuses, 201);
        assertThat(borrowed).isLessThanOrEqualTo(1);
        assertThat(loans.count()).isEqualTo(1 + borrowed);
        expectAvailable(bookId, borrowed == 0);
    }

    private List<Callable<Integer>> borrowRequests(long bookId, int count) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String borrower = "Reader " + i;
            requests.add(() -> tryToBorrow(bookId, borrower).andReturn().getResponse().getStatus());
        }
        return requests;
    }

    /** Sends all the requests at the same moment, and returns their statuses in the same order. */
    private static List<Integer> runConcurrently(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Callable<Integer>> synchronizedRequests = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            synchronizedRequests.add(() -> {
                start.await();
                return request.call();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
            for (Future<Integer> status : executor.invokeAll(synchronizedRequests)) {
                statuses.add(status.get());
            }
        }
        return statuses;
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title) throws Exception {
        return id(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"Someone\"}")
                .andExpect(status().isCreated()));
    }

    private long borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return id(tryToBorrow(bookId, borrower).andExpect(status().isCreated()));
    }

    private ResultActions tryToBorrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private static long id(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

}
