package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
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
    void createBook_returnsTheAvailableBook() throws Exception {
        ResultActions result = postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated());

        long id = books.findAll().getFirst().getId();
        expectJson(result, """
                {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}""".formatted(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \" \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}"})
    void createBook_missingValue_returns422(String body) throws Exception {
        postJson("/books", body).andExpect(status().is(422));

        assertThat(books.count()).isZero();
    }

    @Test
    void createBook_malformedJson_returns400() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void createBook_titleTooLong_returns400() throws Exception {
        postJson("/books", """
                {"title": "%s", "author": "Frank Herbert"}""".formatted("x".repeat(256)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listBooks_empty() throws Exception {
        expectJson(mvc.perform(get("/books")).andExpect(status().isOk()), "[]");
    }

    @Test
    void listBooks_returnsAllBooks() throws Exception {
        long dune = existingBook("Dune");
        long emma = existingBook("Emma");
        borrow(emma);

        expectJson(mvc.perform(get("/books")).andExpect(status().isOk()), """
                [{"id": %d, "title": "Dune", "author": "Someone", "available": true},
                 {"id": %d, "title": "Emma", "author": "Someone", "available": false}]""".formatted(dune, emma));
    }

    @Test
    void getBook_returnsTheBook() throws Exception {
        long id = existingBook("Dune");

        expectJson(mvc.perform(get("/books/{id}", id)).andExpect(status().isOk()), """
                {"id": %d, "title": "Dune", "author": "Someone", "available": true}""".formatted(id));
    }

    @Test
    void getBook_unknown_returns404() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowBook_returnsTheLoanAndMakesTheBookUnavailable() throws Exception {
        long bookId = existingBook("Dune");

        ResultActions result = borrow(bookId).andExpect(status().isCreated());

        expectJson(result, """
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": false}""".formatted(onlyLoanId(), bookId));
        expectAvailable(bookId, false);
    }

    @Test
    void borrowBook_alreadyOnLoan_returns409() throws Exception {
        long bookId = existingBook("Dune");
        borrow(bookId);

        borrow(bookId).andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void borrowBook_unknownBook_returns404() throws Exception {
        borrow(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"  \"}"})
    void borrowBook_missingBorrower_returns422(String body) throws Exception {
        long bookId = existingBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().is(422));

        expectAvailable(bookId, true);
    }

    @Test
    void borrowBook_concurrently_succeedsOnlyOnce() throws Exception {
        long bookId = existingBook("Dune");
        int attempts = 8;
        Callable<Integer> attempt = () -> borrow(bookId).andReturn().getResponse().getStatus();

        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(attempts)) {
            for (Future<Integer> future : executor.invokeAll(Collections.nCopies(attempts, attempt))) {
                statuses.add(future.get());
            }
        }

        assertThat(statuses).containsOnlyOnce(201).containsOnly(201, 409);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void borrowBook_borrowerTooLong_returns400() throws Exception {
        borrow(existingBook("Dune"), "x".repeat(256)).andExpect(status().isBadRequest());
    }

    @Test
    void borrowBook_fourthLoanOfABorrower_returns409() throws Exception {
        borrow(existingBook("A"), "Élodie").andExpect(status().isCreated());
        borrow(existingBook("B"), "élodie").andExpect(status().isCreated());
        borrow(existingBook("C"), "ÉLODIE").andExpect(status().isCreated());
        long fourth = existingBook("D");

        borrow(fourth, "éLODIE").andExpect(status().isConflict());

        expectAvailable(fourth, true);
        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returnLoan_makesRoomForAnotherLoan() throws Exception {
        for (String title : List.of("A", "B", "C")) {
            borrow(existingBook(title)).andExpect(status().isCreated());
        }
        returnLoan(loans.findAll().getFirst().getId()).andExpect(status().isOk());

        borrow(existingBook("D")).andExpect(status().isCreated());
        borrow(existingBook("E")).andExpect(status().isConflict());
    }

    @Test
    void borrowBook_differentBooksConcurrently_neverExceedsTheLimit() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = existingBook("Book " + i);
            attempts.add(() -> borrow(bookId).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(attempts.size())) {
            for (Future<Integer> future : executor.invokeAll(attempts)) {
                statuses.add(future.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409);
        assertThat(Collections.frequency(statuses, 201)).isEqualTo(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void returnLoan_returnsTheLoanAndMakesTheBookAvailable() throws Exception {
        long bookId = existingBook("Dune");
        borrow(bookId);
        long loanId = onlyLoanId();

        ResultActions result = returnLoan(loanId).andExpect(status().isOk());

        expectJson(result, """
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": true}""".formatted(loanId, bookId));
        expectAvailable(bookId, true);
        borrow(bookId).andExpect(status().isCreated());
    }

    @Test
    void returnLoan_alreadyReturned_returns409AndKeepsTheNewLoan() throws Exception {
        long bookId = existingBook("Dune");
        borrow(bookId);
        long loanId = onlyLoanId();
        returnLoan(loanId);
        borrow(bookId);

        returnLoan(loanId).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void returnLoan_unknown_returns404() throws Exception {
        returnLoan(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    private long existingBook(String title) {
        return books.save(new Book(title, "Someone")).getId();
    }

    private long onlyLoanId() {
        List<Loan> all = loans.findAll();
        assertThat(all).hasSize(1);
        return all.getFirst().getId();
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower));
    }

    private ResultActions returnLoan(long loanId) throws Exception {
        return mvc.perform(post("/loans/{id}/return", loanId));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private static void expectJson(ResultActions result, String json) throws Exception {
        result.andExpect(content().json(json, JsonCompareMode.STRICT));
    }
}
