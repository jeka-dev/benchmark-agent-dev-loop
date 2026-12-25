package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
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
    void createsListsAndGetsBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        long id = createBook();

        mvc.perform(get("/books/{id}", id))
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
            "{\"title\":\"  \",\"author\":\"Frank Herbert\"}",
            "{\"title\":\"Dune\",\"author\":\"\"}",
            "{\"title\":null,\"author\":\"Frank Herbert\"}",
            ""
    })
    void rejectsInvalidBooks(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void unknownBookAndLoanAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"\"}", "{\"borrower\":\"  \"}", "{\"borrower\":null}", ""})
    void rejectsInvalidBorrower(String body) throws Exception {
        long id = createBook();

        postJson("/books/" + id + "/loans", body).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books/{id}", id)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        long bookId = createBook();

        String loan = postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ann\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        long loanId = ((Number) JsonPath.read(loan, "$.id")).longValue();

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Bob\"}").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(true));

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Bob\"}").andExpect(status().isCreated());
    }

    @Test
    void concurrentBorrowsProduceOnlyOneLoan() throws Exception {
        long bookId = createBook();
        int threads = 8;
        var start = new CountDownLatch(1);
        Callable<Integer> borrow = () -> {
            start.await();
            return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ann\"}")
                    .andReturn().getResponse().getStatus();
        };

        try (var executor = Executors.newFixedThreadPool(threads)) {
            var futures = IntStream.range(0, threads).mapToObj(i -> executor.submit(borrow)).toList();
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (var future : futures) {
                statuses.add(future.get());
            }
            assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        }
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void rejectsUnreadableAndOverlongValuesAsBadRequests() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
        postJson("/books", "{\"title\":\"" + "x".repeat(256) + "\",\"author\":\"A\"}")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void limitsABorrowerToThreeBooksIgnoringCase() throws Exception {
        long firstLoan = borrow(createBook(), "Émile");
        borrow(createBook(), "émile");
        borrow(createBook(), "ÉMILE");
        long fourthBook = createBook();

        postJson("/books/" + fourthBook + "/loans", "{\"borrower\":\"éMILE\"}").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourthBook)).andExpect(jsonPath("$.available").value(true));
        assertThat(loans.count()).isEqualTo(3);
        borrow(createBook(), "Bob");

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourthBook, "Émile");
        postJson("/books/" + createBook() + "/loans", "{\"borrower\":\"Émile\"}").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsCannotExceedTheLimit() throws Exception {
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            bookIds.add(createBook());
        }
        var start = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();

        try (var executor = Executors.newFixedThreadPool(bookIds.size())) {
            var futures = bookIds.stream().map(id -> executor.submit(() -> {
                start.await();
                return postJson("/books/" + id + "/loans", "{\"borrower\":\"Ann\"}")
                        .andReturn().getResponse().getStatus();
            })).toList();
            start.countDown();
            for (var future : futures) {
                statuses.add(future.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409).filteredOn(code -> code == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    private long borrow(long bookId, String borrower) throws Exception {
        String body = postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long createBook() throws Exception {
        String body = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.available").value(true))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
