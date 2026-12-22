package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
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

/** Exercises the HTTP contract through the whole stack, down to the H2 database. */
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
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsBookWithBothMissingAndTooLongValuesAsMissing() throws Exception {
        postJson("/books", """
                {"title": "%s"}""".formatted("x".repeat(256)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", """
                {"title": "%s", "author": "Frank Herbert"}""".formatted("x".repeat(256)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsNoBooksWhenEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void listsBooks() throws Exception {
        long dune = createBook("Dune", "Frank Herbert");
        long emma = createBook("Emma", "Jane Austen");
        borrow(emma, "Alice");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [
                          {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true},
                          {"id": %d, "title": "Emma", "author": "Jane Austen", "available": false}
                        ]""".formatted(dune, emma)));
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
    void getUnknownBookIsNotFound() throws Exception {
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
    void borrowingBookOnLoanConflicts() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice");

        postJson("/books/" + bookId + "/loans", """
                {"borrower": "Bob"}""").andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void borrowingUnknownBookIsNotFound() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", """
                {"borrower": "Alice"}""").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void returnsLoanAndBookCanBeBorrowedAgain() throws Exception {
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
        expectAvailable(bookId, false);
    }

    @Test
    void returningOldLoanAgainConflictsAndKeepsCurrentLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrow(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void returningUnknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooksOnLoan() throws Exception {
        long firstLoan = borrow(createBook("Book 1", "Anon"), "Élodie");
        borrow(createBook("Book 2", "Anon"), "élodie");
        borrow(createBook("Book 3", "Anon"), "ÉLODIE");
        long fourthBook = createBook("Book 4", "Anon");

        postJson("/books/" + fourthBook + "/loans", """
                {"borrower": "éLoDiE"}""").andExpect(status().isConflict());
        expectAvailable(fourthBook, true);
        assertThat(loans.count()).isEqualTo(3);

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourthBook, "éLoDiE");

        postJson("/books/" + createBook("Book 5", "Anon") + "/loans", """
                {"borrower": "Élodie"}""").andExpect(status().isConflict());
    }

    @Test
    void loanLimitAppliesToEachBorrowerSeparately() throws Exception {
        for (int i = 0; i < 3; i++) {
            borrow(createBook("Book " + i, "Anon"), "Alice");
        }

        borrow(createBook("Dune", "Frank Herbert"), "Bob");
    }

    @Test
    void concurrentLoansCannotExceedTheLimit() throws Exception {
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(createBook("Book " + i, "Anon"));
        }
        Queue<Long> remaining = new ConcurrentLinkedQueue<>(bookIds);

        List<Integer> statuses = statusesOfConcurrent(() -> postJson("/books/" + remaining.remove() + "/loans", """
                {"borrower": "Alice"}"""));

        assertThat(statuses).containsOnly(201, 409);
        assertThat(Collections.frequency(statuses, 201)).isEqualTo(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    @RepeatedTest(20)
    void onlyOneOfSeveralPeopleBorrowingTheSameBookAtOnceSucceeds() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        List<Integer> statuses = statusesOfSimultaneous(16, i -> postLoan(bookId, "Borrower " + i));

        assertThat(statuses).containsOnlyOnce(201).containsOnly(201, 409);
        assertThat(loans.count()).isEqualTo(1);
        expectAvailable(bookId, false);
    }

    @RepeatedTest(20)
    void atMostOnePersonGetsBookBeingReturnedAtTheSameMoment() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");

        List<Integer> statuses = statusesOfSimultaneous(16, i -> i == 0
                ? mvc.perform(post("/loans/{id}/return", loanId))
                : postLoan(bookId, "Borrower " + i));

        assertThat(statuses.getFirst()).isEqualTo(200);
        List<Integer> borrowStatuses = statuses.subList(1, statuses.size());
        assertThat(borrowStatuses).isSubsetOf(201, 409);
        int borrowed = Collections.frequency(borrowStatuses, 201);
        assertThat(borrowed).isLessThanOrEqualTo(1);
        assertThat(loans.findAll()).filteredOn(loan -> !loan.isReturned()).hasSize(borrowed);
        expectAvailable(bookId, borrowed == 0);
    }

    @Test
    void onlyOneOfManyConcurrentRequestsSucceeds() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        assertThat(statusesOfConcurrent(() -> postJson("/books/" + bookId + "/loans", """
                {"borrower": "Alice"}""")))
                .containsOnlyOnce(201)
                .containsOnly(201, 409);
        assertThat(loans.count()).isEqualTo(1);

        long loanId = loans.findAll().getFirst().getId();
        assertThat(statusesOfConcurrent(() -> mvc.perform(post("/loans/{id}/return", loanId))))
                .containsOnlyOnce(200)
                .containsOnly(200, 409);
        expectAvailable(bookId, true);
    }

    private static List<Integer> statusesOfConcurrent(Callable<ResultActions> request) throws Exception {
        Callable<Integer> call = () -> request.call().andReturn().getResponse().getStatus();
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> future : executor.invokeAll(Collections.nCopies(8, call))) {
                statuses.add(future.get());
            }
        }
        return statuses;
    }

    private interface IndexedRequest {
        ResultActions send(int index) throws Exception;
    }

    /** Sends the requests from as many threads, all released together by a barrier. */
    private static List<Integer> statusesOfSimultaneous(int count, IndexedRequest request) throws Exception {
        CyclicBarrier start = new CyclicBarrier(count);
        List<Future<Integer>> futures = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(count)) {
            for (int i = 0; i < count; i++) {
                int index = i;
                futures.add(executor.submit(() -> {
                    start.await();
                    return request.send(index).andReturn().getResponse().getStatus();
                }));
            }
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get());
        }
        return statuses;
    }

    private ResultActions postLoan(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title, String author) throws Exception {
        return createdId(postJson("/books", """
                {"title": "%s", "author": "%s"}""".formatted(title, author)));
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return createdId(postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower)));
    }

    private static long createdId(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }
}
