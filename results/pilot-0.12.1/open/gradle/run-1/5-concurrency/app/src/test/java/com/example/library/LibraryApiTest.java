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
        postJson("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "{\"title\": \"\", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"   \"}",
            "{}"
    })
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void blankValueTakesPrecedenceOverOverlongValue() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(1001) + "\", \"author\": \" \"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(1001) + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsNoBooksWhenEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listsAllBooks() throws Exception {
        long dune = createBook("Dune", "Frank Herbert");
        long emma = createBook("Emma", "Jane Austen");
        borrow(emma, "Alice");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].available").value(false));
    }

    @Test
    void getsBook() throws Exception {
        long id = createBook("Dune", "Frank Herbert");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));

        expectAvailable(bookId, false);
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}").andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", "{\"borrower\": \"Alice\"}").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        for (int round = 1; round <= 50; round++) {
            long bookId = createBook("Book " + round, "A");
            List<Callable<Integer>> attempts = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                attempts.add(borrowAttempt(bookId, "Round " + round + " borrower " + i));
            }

            List<Integer> statuses = runConcurrently(attempts);

            assertThat(statuses).as("round %d", round).containsOnlyOnce(201).containsOnly(201, 409);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
            expectAvailable(bookId, false);
        }
    }

    @Test
    void simultaneousReturnsAndBorrowsNeverLendTheBookTwice() throws Exception {
        for (int round = 1; round <= 50; round++) {
            long bookId = createBook("Book " + round, "A");
            long loanId = borrow(bookId, "Round " + round + " first borrower");
            Callable<Integer> giveBack = () -> mvc.perform(post("/loans/{id}/return", loanId))
                    .andReturn().getResponse().getStatus();
            List<Callable<Integer>> attempts = new ArrayList<>(List.of(giveBack, giveBack));
            for (int i = 0; i < 8; i++) {
                attempts.add(borrowAttempt(bookId, "Round " + round + " borrower " + i));
            }

            List<Integer> statuses = runConcurrently(attempts);

            assertThat(statuses.subList(0, 2)).as("returns, round %d", round).containsExactlyInAnyOrder(200, 409);
            List<Integer> borrows = statuses.subList(2, statuses.size());
            assertThat(borrows).as("borrows, round %d", round).isSubsetOf(201, 409);
            // The book may have been returned too late for everybody, but is never lent twice.
            int lent = Collections.frequency(borrows, 201);
            assertThat(lent).as("borrows, round %d", round).isLessThanOrEqualTo(1);
            expectAvailable(bookId, lent == 0);
        }
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooksOnLoan() throws Exception {
        long firstLoan = borrow(createBook("Book 1", "A"), "Alice");
        borrow(createBook("Book 2", "A"), "ALICE");
        borrow(createBook("Book 3", "A"), "alice");
        long fourth = createBook("Book 4", "A");

        postJson("/books/" + fourth + "/loans", "{\"borrower\": \"aLiCe\"}").andExpect(status().isConflict());
        expectAvailable(fourth, true);

        // Returning a book makes room for exactly one more.
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourth, "Alice");
        long fifth = createBook("Book 5", "A");
        postJson("/books/" + fifth + "/loans", "{\"borrower\": \"Alice\"}").andExpect(status().isConflict());
    }

    @Test
    void loanLimitIsPerBorrower() throws Exception {
        for (int i = 0; i < 3; i++) {
            borrow(createBook("Book " + i, "A"), "Alice");
        }

        borrow(createBook("Another", "A"), "Bob");
    }

    @Test
    void loanLimitHoldsForConcurrentRequests() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "A");
            attempts.add(() -> postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}")
                    .andReturn().getResponse().getStatus());
        }

        assertThat(runConcurrently(attempts)).containsExactlyInAnyOrder(201, 201, 201, 409, 409, 409, 409, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        expectAvailable(bookId, true);
        assertThat(borrow(bookId, "Bob")).isNotEqualTo(loanId);
    }

    @Test
    void cannotReturnLoanTwice() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrow(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    private Callable<Integer> borrowAttempt(long bookId, String borrower) {
        return () -> postJson("/books/" + bookId + "/loans", "{\"borrower\": \"%s\"}".formatted(borrower))
                .andReturn().getResponse().getStatus();
    }

    /** Releases all the attempts at the same moment, and returns their results in the same order. */
    private static List<Integer> runConcurrently(List<Callable<Integer>> attempts) throws Exception {
        CyclicBarrier start = new CyclicBarrier(attempts.size());
        List<Callable<Integer>> simultaneous = new ArrayList<>();
        for (Callable<Integer> attempt : attempts) {
            simultaneous.add(() -> {
                start.await();
                return attempt.call();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(attempts.size())) {
            for (Future<Integer> result : executor.invokeAll(simultaneous)) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title, String author) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"%s\", \"author\": \"%s\"}".formatted(title, author)));
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return idOf(postJson("/books/" + bookId + "/loans", "{\"borrower\": \"%s\"}".formatted(borrower)));
    }

    private static long idOf(ResultActions result) throws Exception {
        String json = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(json, "$.id").longValue();
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }
}
