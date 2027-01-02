package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiTest {

    private static final long UNKNOWN_ID = 999_999;
    private static final String LONG = "x".repeat(256);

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
            "{\"author\": \"A\"}",
            "{\"title\": \"T\"}",
            "{\"title\": \"  \", \"author\": \"A\"}",
            "{\"title\": \"T\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"A\"}"})
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + LONG + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void blankValueTakesPrecedenceOverTooLongValue() throws Exception {
        postJson("/books", "{\"title\": \" \", \"author\": \"" + LONG + "\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void listsBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        long first = createBook("Dune");
        long second = createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[1].id").value(second));
    }

    @Test
    void getsBook() throws Exception {
        long id = createBook("Dune");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
        borrow(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune");

        borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));

        assertAvailable(bookId, false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \" \"}", "{\"borrower\": null}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        assertAvailable(bookId, true);
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune");
        borrow(bookId).andExpect(status().isCreated());

        borrow(bookId).andExpect(status().isConflict());
    }

    @Test
    void returnsLoanAndBookCanBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId));

        returnLoan(loanId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        assertAvailable(bookId, true);
        borrow(bookId).andExpect(status().isCreated());
    }

    @Test
    void returningOldLoanTwiceConflictsAndKeepsCurrentLoan() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId));
        returnLoan(loanId).andExpect(status().isOk());
        borrow(bookId).andExpect(status().isCreated());

        returnLoan(loanId).andExpect(status().isConflict());

        assertAvailable(bookId, false);
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        returnLoan(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    /** Different borrowers, all released at once, over many rounds: a race only shows up some of the time. */
    @Test
    void onlyOneOfSeveralSimultaneousBorrowersGetsTheBook() throws Exception {
        for (int round = 0; round < 50; round++) {
            long bookId = createBook("Book " + round);
            List<Callable<Integer>> attempts = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                String borrower = "Borrower " + round + "-" + i;
                attempts.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
            }

            List<Integer> statuses = runSimultaneously(attempts);

            assertThat(statuses).as("round %d", round).containsOnly(201, 409);
            assertThat(Collections.frequency(statuses, 201)).as("round %d: %s", round, statuses).isEqualTo(1);
            assertThat(loans.count()).isEqualTo(round + 1);
            assertAvailable(bookId, false);
        }
    }

    @Test
    void atMostOneBorrowerGetsABookBeingReturned() throws Exception {
        for (int round = 0; round < 50; round++) {
            long bookId = createBook("Book " + round);
            long loanId = idOf(borrow(bookId, "Previous " + round).andExpect(status().isCreated()));
            List<Callable<Integer>> attempts = new ArrayList<>();
            attempts.add(() -> returnLoan(loanId).andReturn().getResponse().getStatus());
            for (int i = 0; i < 8; i++) {
                String borrower = "Borrower " + round + "-" + i;
                attempts.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
            }

            List<Integer> statuses = runSimultaneously(attempts);

            assertThat(statuses.getFirst()).isEqualTo(200);
            List<Integer> borrows = statuses.subList(1, statuses.size());
            assertThat(borrows).as("round %d", round).isSubsetOf(201, 409);
            int successes = Collections.frequency(borrows, 201);
            assertThat(successes).as("round %d: %s", round, borrows).isLessThanOrEqualTo(1);
            assertAvailable(bookId, successes == 0);

        }
    }

    @Test
    void borrowerIsLimitedToThreeBooksIgnoringCase() throws Exception {
        long firstLoan = idOf(borrow(createBook("A"), "Zoé").andExpect(status().isCreated()));
        borrow(createBook("B"), "ZOÉ").andExpect(status().isCreated());
        borrow(createBook("C"), "zoé").andExpect(status().isCreated());
        long fourth = createBook("D");

        borrow(fourth, "zOÉ").andExpect(status().isConflict());
        assertAvailable(fourth, true);

        returnLoan(firstLoan).andExpect(status().isOk());
        borrow(fourth, "Zoé").andExpect(status().isCreated());
        borrow(createBook("E"), "Zoé").andExpect(status().isConflict());
    }

    @Test
    void limitIsPerBorrower() throws Exception {
        for (String title : List.of("A", "B", "C")) {
            borrow(createBook(title), "Alice").andExpect(status().isCreated());
        }

        borrow(createBook("D"), "Bob").andExpect(status().isCreated());
    }

    @Test
    void concurrentBorrowsCannotExceedTheLimit() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i);
            attempts.add(() -> borrow(bookId).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runSimultaneously(attempts);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(Collections.frequency(statuses, 201)).isEqualTo(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    /** Runs the attempts on one thread each, started together, and returns their results in order. */
    private static List<Integer> runSimultaneously(List<Callable<Integer>> attempts) throws Exception {
        CyclicBarrier start = new CyclicBarrier(attempts.size());
        List<Callable<Integer>> synchronizedAttempts = attempts.stream()
                .<Callable<Integer>>map(attempt -> () -> {
                    start.await();
                    return attempt.call();
                })
                .toList();
        List<Integer> results = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(attempts.size())) {
            for (Future<Integer> result : executor.invokeAll(synchronizedAttempts)) {
                results.add(result.get());
            }
        }
        return results;
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private ResultActions returnLoan(long loanId) throws Exception {
        return mvc.perform(post("/loans/{id}/return", loanId));
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"Someone\"}")
                .andExpect(status().isCreated()));
    }

    private void assertAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
