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
    void createsListsAndReadsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());

        int id = createBook();

        mvc.perform(get("/books/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\":\"Dune\"}",
            "{\"author\":\"Frank Herbert\"}",
            "{\"title\":\" \",\"author\":\"Frank Herbert\"}",
            "{\"title\":\"Dune\",\"author\":\"\"}",
            "null",
            ""
    })
    void rejectsMissingOrBlankBookValues(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void borrowsAndReturnsBook() throws Exception {
        int bookId = createBook();

        String json = borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        int loanId = JsonPath.read(json, "$.id");

        mvc.perform(get("/books/" + bookId)).andExpect(jsonPath("$.available").value(false));
        borrow(bookId).andExpect(status().isConflict());

        mvc.perform(post("/loans/" + loanId + "/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(true));

        mvc.perform(get("/books/" + bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/" + loanId + "/return")).andExpect(status().isConflict());
        borrow(bookId).andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"\"}", "{\"borrower\":\"  \"}", "null", ""})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        int bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books/" + bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        borrow(999999).andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowsCreateOneLoan() throws Exception {
        int bookId = createBook();
        Callable<Integer> attempt = () -> borrow(bookId).andReturn().getResponse().getStatus();

        try (var executor = Executors.newFixedThreadPool(8)) {
            List<Integer> statuses = executor
                    .invokeAll(IntStream.range(0, 8).mapToObj(i -> attempt).toList())
                    .stream().map(future -> future.resultNow()).toList();
            assertThat(statuses).containsOnlyOnce(201).filteredOn(s -> s == 409).hasSize(7);
        }
        assertThat(loans.count()).isOne();
    }

    @Test
    void rejectsMalformedOrTooLongValues() throws Exception {
        int bookId = createBook();
        String tooLong = "a".repeat(256);

        postJson("/books", "not json").andExpect(status().isBadRequest());
        postJson("/books", "{\"title\":\"" + tooLong + "\",\"author\":\"x\"}").andExpect(status().isBadRequest());
        postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + tooLong + "\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void limitsLoansPerBorrowerIgnoringCase() throws Exception {
        int loanId = JsonPath.read(borrow(createBook(), "Ada").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        borrow(createBook(), "ADA").andExpect(status().isCreated());
        borrow(createBook(), "ada").andExpect(status().isCreated());
        int fourth = createBook();

        borrow(fourth, "aDa").andExpect(status().isConflict());
        mvc.perform(get("/books/" + fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(fourth, "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/" + loanId + "/return")).andExpect(status().isOk());
        borrow(createBook(), "Ada").andExpect(status().isCreated());
        borrow(createBook(), "Ada").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsRespectTheLimit() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            int bookId = createBook();
            String borrower = i % 2 == 0 ? "Ada" : "ADA";
            attempts.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
        }

        try (var executor = Executors.newFixedThreadPool(12)) {
            List<Integer> statuses = executor.invokeAll(attempts).stream().map(future -> future.resultNow()).toList();
            assertThat(statuses).filteredOn(s -> s == 201).hasSize(3);
            assertThat(statuses).filteredOn(s -> s == 409).hasSize(9);
        }
        assertThat(loans.count()).isEqualTo(3);
    }

    private int createBook() throws Exception {
        String json = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.available").value(true))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private ResultActions borrow(int bookId) throws Exception {
        return borrow(bookId, "Ada");
    }

    private ResultActions borrow(int bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
