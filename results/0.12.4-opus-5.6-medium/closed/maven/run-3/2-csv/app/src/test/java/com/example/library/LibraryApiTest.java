package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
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
                {"title": "Dune", "author": "Frank Herbert"}""").andExpect(status().isCreated());

        long id = books.findAll().getFirst().getId();
        result.andExpect(content().json("""
                {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}"""
                .formatted(id), JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "not json"
    })
    void rejectsInvalidBook(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \"A\"}".formatted("x".repeat(1001)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk())
                .andExpect(content().json("[]", JsonCompareMode.STRICT));

        long first = givenBook("Dune");
        long second = givenBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].id").value(second));
    }

    @Test
    void getsBook() throws Exception {
        long id = givenBook("Dune");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "title": "Dune", "author": "Author", "available": true}"""
                        .formatted(id), JsonCompareMode.STRICT));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
        borrow(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = givenBook("Dune");

        ResultActions result = borrow(bookId).andExpect(status().isCreated());

        long loanId = loans.findAll().getFirst().getId();
        result.andExpect(content().json("""
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": false}"""
                .formatted(loanId, bookId), JsonCompareMode.STRICT));
        expectAvailable(bookId, false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \" \"}", "{\"borrower\": null}"})
    void rejectsInvalidBorrower(String body) throws Exception {
        long bookId = givenBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isBadRequest());
        expectAvailable(bookId, true);
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = givenBook("Dune");
        borrow(bookId).andExpect(status().isCreated());

        borrow(bookId).andExpect(status().isConflict());
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = givenBook("Dune");
        borrow(bookId);
        long loanId = loans.findAll().getFirst().getId();

        giveBack(loanId)
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "bookId": %d, "borrower": "Alice", "returned": true}"""
                        .formatted(loanId, bookId), JsonCompareMode.STRICT));
        expectAvailable(bookId, true);

        borrow(bookId).andExpect(status().isCreated());

        // Returning the old loan again must not release the new one.
        giveBack(loanId).andExpect(status().isConflict());
        expectAvailable(bookId, false);
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        giveBack(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsBorrowAndReturnOnlyOnce() throws Exception {
        long bookId = givenBook("Dune");

        assertThat(statusesOfConcurrent(() -> borrow(bookId)))
                .containsOnlyOnce(201).containsOnly(201, 409);
        assertThat(loans.count()).isEqualTo(1);

        long loanId = loans.findAll().getFirst().getId();
        assertThat(statusesOfConcurrent(() -> giveBack(loanId)))
                .containsOnlyOnce(200).containsOnly(200, 409);
        expectAvailable(bookId, true);
    }

    private List<Integer> statusesOfConcurrent(Callable<ResultActions> request) throws Exception {
        Callable<Integer> call = () -> request.call().andReturn().getResponse().getStatus();
        try (var executor = Executors.newFixedThreadPool(8)) {
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : executor.invokeAll(Collections.nCopies(8, call))) {
                statuses.add(future.get());
            }
            return statuses;
        }
    }

    private long givenBook(String title) {
        return books.save(new Book(title, "Author")).getId();
    }

    private ResultActions borrow(long bookId) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}");
    }

    private ResultActions giveBack(long loanId) throws Exception {
        return mvc.perform(post("/loans/{id}/return", loanId));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
