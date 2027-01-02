package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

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

@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiTest {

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
    void createsListsAndFetchesBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        long id = createBook();

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\":\"Dune\"}",
            "{\"author\":\"Frank Herbert\"}",
            "{\"title\":\" \",\"author\":\"Frank Herbert\"}",
            "{\"title\":\"Dune\",\"author\":\"\"}",
            "{\"title\":null,\"author\":\"Frank Herbert\"}",
            "null",
            ""
    })
    void rejectsMissingOrBlankBookValues(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOtherwiseInvalidBooksAsBadRequests() throws Exception {
        String tooLong = "x".repeat(256);

        postJson("/books", "not json").andExpect(status().isBadRequest());
        postJson("/books", "{\"title\":\"" + tooLong + "\",\"author\":\"A\"}")
                .andExpect(status().isBadRequest());
        postJson("/books", "{\"title\":\"" + tooLong + "\",\"author\":\"\"}")
                .andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void limitsABorrowerToThreeBooksIgnoringCase() throws Exception {
        long first = createBook();
        long second = createBook();
        long third = createBook();
        long fourth = createBook();
        String loan = borrow(first, "Ada").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        borrow(second, "ADA").andExpect(status().isCreated());
        borrow(third, "ada").andExpect(status().isCreated());

        borrow(fourth, "aDa").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(999999, "Ada").andExpect(status().isNotFound());
        borrow(fourth, "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", JsonPath.parse(loan).read("$.id", Long.class)))
                .andExpect(status().isOk());
        borrow(first, "Ada").andExpect(status().isCreated());
    }

    @Test
    void keepsTheLoanLimitUnderConcurrentRequests() throws Exception {
        var requests = new ArrayList<Callable<Integer>>();
        for (int i = 0; i < 16; i++) {
            long bookId = createBook();
            requests.add(() -> borrow(bookId).andReturn().getResponse().getStatus());
        }

        try (var executor = Executors.newFixedThreadPool(8)) {
            var statuses = executor.invokeAll(requests).stream().map(f -> f.resultNow()).toList();
            assertThat(statuses).containsOnly(201, 409).filteredOn(s -> s == 201).hasSize(3);
        }
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        long bookId = createBook();

        String loan = borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        long loanId = JsonPath.parse(loan).read("$.id", Long.class);

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        borrow(bookId).andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        borrow(bookId).andExpect(status().isCreated());
        // Returning the old loan again must not free the newly borrowed book.
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"\"}", "{\"borrower\":\"  \"}", ""})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void returnsNotFoundForUnknownIds() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        borrow(999999).andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void lendsABookOnlyOnceUnderConcurrentRequests() throws Exception {
        long bookId = createBook();
        List<Callable<Integer>> requests = IntStream.range(0, 16)
                .<Callable<Integer>>mapToObj(i -> () -> borrow(bookId).andReturn().getResponse().getStatus())
                .toList();

        try (var executor = Executors.newFixedThreadPool(8)) {
            var statuses = executor.invokeAll(requests).stream().map(f -> f.resultNow()).toList();
            assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        }
        assertThat(loans.count()).isEqualTo(1);
    }

    private long createBook() throws Exception {
        String body = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.available").value(true))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.parse(body).read("$.id", Long.class);
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Ada");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
