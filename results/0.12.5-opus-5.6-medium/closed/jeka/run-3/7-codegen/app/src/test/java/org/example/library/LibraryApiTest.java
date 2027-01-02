package org.example.library;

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
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void createsBook() throws Exception {
        ResultActions result = postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""");

        long id = books.findAll().getFirst().getId();
        result.andExpect(status().isCreated())
                .andExpect(content().json(bookJson(id, true), JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"author\": \"a\"}",
            "{\"title\": \"t\"}",
            "{\"title\": \" \", \"author\": \"a\"}",
            "{\"title\": \"t\", \"author\": \"\"}",
            "{\"title\": \"t\", \"author\": null}"})
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"a\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk())
                .andExpect(content().json("[]", JsonCompareMode.STRICT));

        long first = givenBook();
        long second = givenBook();

        mvc.perform(get("/books")).andExpect(status().isOk())
                .andExpect(content().json("[" + bookJson(first, true) + "," + bookJson(second, true) + "]",
                        JsonCompareMode.STRICT));
    }

    @Test
    void getsBook() throws Exception {
        expectBook(givenBook(), true);
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsThenReturnsThenBorrowsAgain() throws Exception {
        long bookId = givenBook();

        ResultActions borrowed = borrow(bookId);
        long loanId = loans.findAll().getFirst().getId();
        borrowed.andExpect(status().isCreated())
                .andExpect(content().json(loanJson(loanId, bookId, false), JsonCompareMode.STRICT));
        expectBook(bookId, false);

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk())
                .andExpect(content().json(loanJson(loanId, bookId, true), JsonCompareMode.STRICT));
        expectBook(bookId, true);

        borrow(bookId).andExpect(status().isCreated());
        expectBook(bookId, false);
    }

    @Test
    void borrowingBookOnLoanConflicts() throws Exception {
        long bookId = givenBook();
        borrow(bookId).andExpect(status().isCreated());

        borrow(bookId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Book " + bookId + " is already on loan"));

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void borrowingUnknownBookIsNotFound() throws Exception {
        borrow(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"  \"}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = givenBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectBook(bookId, true);
    }

    @Test
    void returningTwiceConflictsAndKeepsNewLoan() throws Exception {
        long bookId = givenBook();
        borrow(bookId);
        long loanId = loans.findAll().getFirst().getId();
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrow(bookId).andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        expectBook(bookId, false);
    }

    @Test
    void returningUnknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfConcurrentBorrowingsSucceeds() throws Exception {
        long bookId = givenBook();
        Callable<Integer> borrowing = () -> borrow(bookId).andReturn().getResponse().getStatus();

        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> future : executor.invokeAll(Collections.nCopies(8, borrowing))) {
                statuses.add(future.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void missingValuePrevailsOverTooLongOne() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Missing or blank: author"));
    }

    @Test
    void borrowerIsLimitedToThreeBooksIgnoringCase() throws Exception {
        borrow(givenBook(), "Alice").andExpect(status().isCreated());
        borrow(givenBook(), "ALICE").andExpect(status().isCreated());
        borrow(givenBook(), "alice").andExpect(status().isCreated());
        long fourth = givenBook();

        borrow(fourth, "aLiCe").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("aLiCe already has 3 books on loan"));
        expectBook(fourth, true);

        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningBookMakesRoomForAnotherLoan() throws Exception {
        for (int i = 0; i < 3; i++) {
            borrow(givenBook()).andExpect(status().isCreated());
        }
        long next = givenBook();
        borrow(next).andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loans.findAll().getFirst().getId())).andExpect(status().isOk());

        borrow(next).andExpect(status().isCreated());
        borrow(givenBook()).andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowingsDoNotExceedLimit() throws Exception {
        List<Callable<Integer>> borrowings = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = givenBook();
            borrowings.add(() -> borrow(bookId).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> future : executor.invokeAll(borrowings)) {
                statuses.add(future.get());
            }
        }

        assertThat(statuses).containsExactlyInAnyOrder(201, 201, 201, 409, 409, 409, 409, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    private long givenBook() {
        return books.save(new Book("Dune", "Frank Herbert")).getId();
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectBook(long id, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", id)).andExpect(status().isOk())
                .andExpect(content().json(bookJson(id, available), JsonCompareMode.STRICT));
    }

    private static String bookJson(long id, boolean available) {
        return """
                {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": %b}""".formatted(id, available);
    }

    private static String loanJson(long id, long bookId, boolean returned) {
        return """
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": %b}""".formatted(id, bookId, returned);
    }
}
