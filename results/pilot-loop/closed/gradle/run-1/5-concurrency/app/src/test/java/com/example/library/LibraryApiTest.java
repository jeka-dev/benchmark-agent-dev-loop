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
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}"
    })
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}")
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
        long first = createBook("Dune", "Frank Herbert");
        long second = createBook("Emma", "Jane Austen");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].id").value(second))
                .andExpect(jsonPath("$[1].title").value("Emma"));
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

        borrow(bookId, "Alice")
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
        borrow(bookId, "Alice").andExpect(status().isCreated());

        borrow(bookId, "Bob").andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = idOf(borrow(bookId, "Alice"));

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        expectAvailable(bookId, true);
        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void cannotReturnLoanTwice() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = idOf(borrow(bookId, "Alice"));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrow(bookId, "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        // Bob's loan must not be affected by the rejected return.
        expectAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void missingValueTakesPrecedenceOverTooLongOne() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.detail").value("Missing or blank: author"));
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooks() throws Exception {
        borrow(createBook("Book 1", "A"), "Émile").andExpect(status().isCreated());
        borrow(createBook("Book 2", "A"), "émile").andExpect(status().isCreated());
        borrow(createBook("Book 3", "A"), "ÉMILE").andExpect(status().isCreated());
        long fourth = createBook("Book 4", "A");

        borrow(fourth, "éMILE").andExpect(status().isConflict());

        expectAvailable(fourth, true);
        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningBookMakesRoomForAnother() throws Exception {
        long loanId = idOf(borrow(createBook("Book 1", "A"), "Alice"));
        borrow(createBook("Book 2", "A"), "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 3", "A"), "Alice").andExpect(status().isCreated());
        long fourth = createBook("Book 4", "A");
        long fifth = createBook("Book 5", "A");
        borrow(fourth, "Alice").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());

        borrow(fourth, "Alice").andExpect(status().isCreated());
        borrow(fifth, "Alice").andExpect(status().isConflict());
    }

    @Test
    void concurrentLoansCannotExceedTheLimit() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "A");
            String borrower = i % 2 == 0 ? "alice" : "ALICE";
            attempts.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(attempts);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses).filteredOn(status -> status == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    @RepeatedTest(20)
    void onlyOneOfManyConcurrentBorrowersGetsTheBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        List<Integer> statuses = runConcurrently(borrowAttempts(bookId, 16));

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
        expectAvailable(bookId, false);
    }

    @RepeatedTest(20)
    void bookIsNotLentTwiceWhenBorrowedWhileBeingReturned() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = idOf(borrow(bookId, "Alice"));
        Callable<Integer> giveBack =
                () -> mvc.perform(post("/loans/{id}/return", loanId)).andReturn().getResponse().getStatus();
        List<Callable<Integer>> attempts = new ArrayList<>(Collections.nCopies(3, giveBack));
        attempts.addAll(borrowAttempts(bookId, 13));

        List<Integer> statuses = runConcurrently(attempts);

        assertThat(statuses.subList(0, 3)).containsOnly(200, 409).containsOnlyOnce(200);
        // Every borrower may have come before the return, in which case nobody gets the book.
        List<Integer> borrowStatuses = statuses.subList(3, statuses.size());
        assertThat(borrowStatuses).isSubsetOf(201, 409);
        long borrowed = borrowStatuses.stream().filter(status -> status == 201).count();
        assertThat(borrowed).isLessThanOrEqualTo(1);
        expectAvailable(bookId, borrowed == 0);
    }

    private List<Callable<Integer>> borrowAttempts(long bookId, int borrowers) {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < borrowers; i++) {
            String borrower = "Borrower " + i;
            attempts.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
        }
        return attempts;
    }

    /** Runs all the attempts at the same moment and returns their results in the same order. */
    private static List<Integer> runConcurrently(List<Callable<Integer>> attempts) throws Exception {
        CyclicBarrier start = new CyclicBarrier(attempts.size());
        List<Integer> results = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(attempts.size())) {
            List<Callable<Integer>> synchronizedAttempts = attempts.stream()
                    .<Callable<Integer>>map(attempt -> () -> {
                        start.await();
                        return attempt.call();
                    })
                    .toList();
            for (Future<Integer> result : executor.invokeAll(synchronizedAttempts)) {
                results.add(result.get());
            }
        }
        return results;
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title, String author) throws Exception {
        return idOf(postJson("/books", """
                {"title": "%s", "author": "%s"}""".formatted(title, author)).andExpect(status().isCreated()));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
