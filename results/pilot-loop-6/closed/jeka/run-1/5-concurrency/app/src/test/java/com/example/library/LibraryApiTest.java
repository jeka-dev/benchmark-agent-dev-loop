package com.example.library;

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
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}"})
    void rejectsBookWithMissingValue(String json) throws Exception {
        postJson("/books", json)
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(422));
        assertEquals(0, books.count());
    }

    @Test
    void blankValuePrevailsOverTooLongOne() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \" \"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"Frank Herbert\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        long dune = createBook("Dune");
        long emma = createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].id").value(emma));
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

        expectAvailable(bookId, false);
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune");
        borrow(bookId).andExpect(status().isCreated());

        borrow(bookId).andExpect(status().isConflict());

        assertEquals(1, loans.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}", "{\"borrower\": null}"})
    void rejectsMissingBorrower(String json) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", json).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void returnsBook() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId));

        returnLoan(loanId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        expectAvailable(bookId, true);
        borrow(bookId).andExpect(status().isCreated());
    }

    @Test
    void cannotReturnLoanTwice() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId));
        returnLoan(loanId).andExpect(status().isOk());
        borrow(bookId).andExpect(status().isCreated());

        returnLoan(loanId).andExpect(status().isConflict());

        // The second loan is not affected
        expectAvailable(bookId, false);
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        returnLoan(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfSeveralPeopleBorrowsTheSameBookAtTheSameTime() throws Exception {
        int people = 16;
        // A race does not show up each time, hence the rounds
        int rounds = 25;
        try (var executor = Executors.newFixedThreadPool(people)) {
            for (int round = 0; round < rounds; round++) {
                long bookId = createBook("Book " + round);
                CyclicBarrier start = new CyclicBarrier(people);
                List<Future<Integer>> responses = new ArrayList<>();
                for (int i = 0; i < people; i++) {
                    String borrower = "Person " + round + "-" + i;
                    responses.add(executor.submit(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return borrow(bookId, borrower).andReturn().getResponse().getStatus();
                    }));
                }

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> response : responses) {
                    statuses.add(response.get());
                }

                assertEquals(1, Collections.frequency(statuses, 201), statuses::toString);
                assertEquals(people - 1, Collections.frequency(statuses, 409), statuses::toString);
                assertEquals(round + 1, loans.count());
                expectAvailable(bookId, false);
            }
        }
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooks() throws Exception {
        long firstLoan = idOf(borrow(createBook("Book 1"), "Alice"));
        borrow(createBook("Book 2"), "ALICE").andExpect(status().isCreated());
        borrow(createBook("Book 3"), "alice").andExpect(status().isCreated());
        long fourth = createBook("Book 4");

        borrow(fourth, "aLiCe").andExpect(status().isConflict());
        expectAvailable(fourth, true);

        // Other borrowers are not affected
        borrow(createBook("Book 5"), "Bob").andExpect(status().isCreated());

        // Returning a book makes room for exactly one other
        returnLoan(firstLoan).andExpect(status().isOk());
        borrow(fourth, "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 6"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void unknownBookIsNotFoundEvenAtTheLimit() throws Exception {
        for (int i = 0; i < 3; i++) {
            borrow(createBook("Book " + i)).andExpect(status().isCreated());
        }
        borrow(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowingsCannotExceedTheLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i);
            String borrower = i % 2 == 0 ? "Alice" : "ALICE";
            requests.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(requests.size())) {
            for (Future<Integer> status : executor.invokeAll(requests)) {
                statuses.add(status.get());
            }
        }

        assertEquals(3, Collections.frequency(statuses, 201), statuses::toString);
        assertEquals(5, Collections.frequency(statuses, 409), statuses::toString);
        assertEquals(3, loans.count());
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"Someone\"}"));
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

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

}
