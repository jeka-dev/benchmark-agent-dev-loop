package library;

import com.jayway.jsonpath.JsonPath;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiIT {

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
    void createBook_returnsAvailableBook() throws Exception {
        postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \" \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}"})
    void createBook_missingValue_returns422(String body) throws Exception {
        postJson("/books", body)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
        assertEquals(0, books.count());
    }

    @Test
    void createBook_malformedJson_returns400() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void createBook_tooLongTitleAndMissingAuthor_returns422() throws Exception {
        postJson("/books", "{\"title\": \"%s\"}".formatted("x".repeat(256)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void createBook_tooLongTitle_returns400() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \"A\"}".formatted("x".repeat(256)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listBooks_empty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listBooks_returnsAll() throws Exception {
        createBook("Dune");
        long emma = createBook("Emma");
        borrow(emma);

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Emma"))
                .andExpect(jsonPath("$[1].available").value(false));
    }

    @Test
    void getBook() throws Exception {
        long id = createBook("Dune");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"));
    }

    @Test
    void getBook_unknown_returns404() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowBook_makesItUnavailable() throws Exception {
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
    void borrowBook_alreadyOnLoan_returns409() throws Exception {
        long bookId = createBook("Dune");
        borrow(bookId);

        postJson("/books/" + bookId + "/loans", """
                {"borrower": "Bob"}""").andExpect(status().isConflict());
        assertEquals(1, loans.count());
    }

    @Test
    void borrowBook_unknown_returns404() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", """
                {"borrower": "Alice"}""").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void borrowBook_missingBorrower_returns422(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        expectAvailable(bookId, true);
    }

    @Test
    void borrowBook_atTheSameMoment_exactlyOneSucceeds() throws Exception {
        int borrowers = 16;
        // Several rounds, as a race condition does not show up every time
        for (int round = 1; round <= 30; round++) {
            long bookId = createBook("Book " + round);
            List<Callable<Integer>> requests = new ArrayList<>();
            for (int i = 0; i < borrowers; i++) {
                // Distinct borrowers, so that the loan limit cannot be what refuses a request
                String body = "{\"borrower\": \"Borrower %d-%d\"}".formatted(round, i);
                requests.add(() -> postJson("/books/" + bookId + "/loans", body)
                        .andReturn().getResponse().getStatus());
            }

            List<Integer> statuses = runConcurrently(requests);

            assertEquals(1, Collections.frequency(statuses, 201), "Round " + round + ": " + statuses);
            assertEquals(borrowers - 1, Collections.frequency(statuses, 409), "Round " + round + ": " + statuses);
            assertEquals(round, loans.count());
            expectAvailable(bookId, false);
        }
    }

    @Test
    void borrowBook_moreThanThreeAtOnce_returns409UntilOneIsReturned() throws Exception {
        long firstLoan = borrow(createBook("Book 1"), "Alice");
        borrow(createBook("Book 2"), "ALICE");
        borrow(createBook("Book 3"), "alice");
        long fourth = createBook("Book 4");

        postJson("/books/" + fourth + "/loans", """
                {"borrower": "aLiCe"}""").andExpect(status().isConflict());
        assertEquals(3, loans.count());
        expectAvailable(fourth, true);

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourth, "aLiCe");
        postJson("/books/" + createBook("Book 5") + "/loans", """
                {"borrower": "Alice"}""").andExpect(status().isConflict());
    }

    @Test
    void borrowBook_limitIsPerBorrower() throws Exception {
        for (int i = 0; i < 3; i++) {
            borrow(createBook("Book"), "Alice");
        }
        borrow(createBook("Book"), "Bob");
    }

    @Test
    void borrowBook_concurrentlyBySameBorrower_neverExceedsLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i);
            requests.add(() -> postJson("/books/" + bookId + "/loans", """
                    {"borrower": "Alice"}""").andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(requests);

        assertEquals(3, Collections.frequency(statuses, 201), statuses.toString());
        assertEquals(5, Collections.frequency(statuses, 409), statuses.toString());
    }

    @Test
    void returnLoan_makesBookAvailableAgain() throws Exception {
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
    void returnLoan_alreadyReturned_returns409() throws Exception {
        long bookId = createBook("Dune");
        long firstLoan = borrow(bookId);
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(bookId);

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isConflict());
        expectAvailable(bookId, false);
    }

    @Test
    void returnLoan_unknown_returns404() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title) throws Exception {
        return id(postJson("/books", "{\"title\": \"%s\", \"author\": \"Someone\"}".formatted(title)));
    }

    private long borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return id(postJson("/books/" + bookId + "/loans", "{\"borrower\": \"%s\"}".formatted(borrower)));
    }

    /** Runs the requests at the same moment: each thread waits until all the others are ready. */
    private static List<Integer> runConcurrently(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier allReady = new CyclicBarrier(requests.size());
        List<Future<Integer>> results = new ArrayList<>();
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(requests.size())) {
            for (Callable<Integer> request : requests) {
                results.add(executor.submit(() -> {
                    allReady.await();
                    return request.call();
                }));
            }
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private static long id(ResultActions created) throws Exception {
        String body = created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

}
