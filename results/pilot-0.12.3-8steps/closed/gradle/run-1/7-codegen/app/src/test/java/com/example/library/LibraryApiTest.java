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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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

/** Exercises the HTTP contract through the full stack, down to the H2 database. */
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
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}"
    })
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "", "[]"})
    void rejectsMalformedBody(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void blankValueTakesPrecedenceOverTooLongValue() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \" \"}".formatted("x".repeat(1001)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \"A\"}".formatted("x".repeat(1001)))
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
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].available").value(false));
    }

    @Test
    void getsBookById() throws Exception {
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
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice");

        postJson("/books/" + bookId + "/loans", """
                {"borrower": "Bob"}""")
                .andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", """
                {"borrower": "Alice"}""")
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));
        expectAvailable(bookId, true);

        assertThat(borrow(bookId, "Bob")).isNotEqualTo(loanId);
        expectAvailable(bookId, false);
    }

    @Test
    void returningTwiceConflictsAndLeavesTheNewLoanUntouched() throws Exception {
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

    @RepeatedTest(20) // a race shows up only in some of the runs
    void concurrentBorrowsOfTheSameBookYieldASingleLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            // Different people, so that the limit of loans per borrower cannot hide a double loan.
            String borrower = "Borrower " + i;
            attempts.add(() -> postJson("/books/" + bookId + "/loans", """
                    {"borrower": "%s"}""".formatted(borrower)).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(attempts);

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
        expectAvailable(bookId, false);
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooksOnLoan() throws Exception {
        borrow(createBook("Book 1", "A"), "Alice");
        borrow(createBook("Book 2", "A"), "ALICE");
        borrow(createBook("Book 3", "A"), "alice");
        long fourth = createBook("Book 4", "A");

        postJson("/books/" + fourth + "/loans", """
                {"borrower": "aLiCe"}""")
                .andExpect(status().isConflict());

        expectAvailable(fourth, true);
        assertThat(loans.count()).isEqualTo(3);
        borrow(fourth, "Bob");
    }

    @Test
    void returningABookMakesRoomForExactlyOneMore() throws Exception {
        long loanId = borrow(createBook("Book 1", "A"), "Élodie");
        borrow(createBook("Book 2", "A"), "Élodie");
        borrow(createBook("Book 3", "A"), "Élodie");
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());

        borrow(createBook("Book 4", "A"), "élodie");

        postJson("/books/" + createBook("Book 5", "A") + "/loans", """
                {"borrower": "Élodie"}""")
                .andExpect(status().isConflict());
    }

    @RepeatedTest(20) // a race shows up only in some of the runs
    void concurrentBorrowsOfDifferentBooksRespectTheLimit() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "A");
            String borrower = i % 2 == 0 ? "Alice" : "alice";
            attempts.add(() -> postJson("/books/" + bookId + "/loans", """
                    {"borrower": "%s"}""".formatted(borrower)).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(attempts);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(Collections.frequency(statuses, 201)).isEqualTo(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    /** Releases all the attempts at once, to make them overlap as much as possible. */
    private static List<Integer> runConcurrently(List<Callable<Integer>> attempts) throws Exception {
        CyclicBarrier start = new CyclicBarrier(attempts.size());
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(attempts.size())) {
            List<Future<Integer>> results = new ArrayList<>();
            for (Callable<Integer> attempt : attempts) {
                results.add(executor.submit(() -> {
                    start.await();
                    return attempt.call();
                }));
            }
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title, String author) throws Exception {
        return idOf(postJson("/books", """
                {"title": "%s", "author": "%s"}""".formatted(title, author)));
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return idOf(postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower)));
    }

    private static long idOf(ResultActions result) throws Exception {
        String json = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(json, "$.id").longValue();
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }
}
