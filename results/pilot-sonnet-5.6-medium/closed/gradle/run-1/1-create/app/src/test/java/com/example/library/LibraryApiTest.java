package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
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
    void createsAndFetchesABook() throws Exception {
        long id = createdId(postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true)));

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"));
    }

    @Test
    void listsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(content().json("[]"));

        createBook("Dune");
        createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].title").value("Emma"));
    }

    @Test
    void acceptsTitlesLongerThan255Characters() throws Exception {
        String title = "x".repeat(1000);

        postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"A\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value(title));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "not json",
            ""
    })
    void rejectsInvalidBooks(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\": \"Ann\"}").andExpect(status().isNotFound());
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        long bookId = createBook("Dune");

        long loanId = createdId(borrow(bookId, "Ann")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false)));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));

        borrow(bookId, "Bob").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        borrow(bookId, "Bob").andExpect(status().isCreated());
        // Returning the old loan again must not free the book that is now lent to Bob.
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"   \"}", "{\"borrower\": null}", ""})
    void rejectsInvalidBorrowers(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isBadRequest());

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsCannotBorrowTheSameBookTwice() throws Exception {
        long bookId = createBook("Dune");
        int requests = 8;
        var start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(requests)) {
            List<Future<Integer>> results = IntStream.range(0, requests)
                    .mapToObj(i -> executor.submit(() -> {
                        start.await();
                        return borrow(bookId, "Reader " + i).andReturn().getResponse().getStatus();
                    }))
                    .toList();
            start.countDown();

            var statuses = new java.util.ArrayList<Integer>();
            for (var result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        }
        assertThat(loans.count()).isEqualTo(1);
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private long createBook(String title) throws Exception {
        return createdId(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"Someone\"}")
                .andExpect(status().isCreated()));
    }

    private static long createdId(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
