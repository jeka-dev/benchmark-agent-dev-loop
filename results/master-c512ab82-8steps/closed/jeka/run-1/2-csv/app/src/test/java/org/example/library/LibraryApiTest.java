package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.example.library.book.BookRepository;
import org.example.library.loan.LoanRepository;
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

        expectJson(result, """
                {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}""".formatted(id(result)));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \" \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "not json"})
    void rejectsInvalidBook(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", """
                {"title": "%s", "author": "x"}""".formatted("x".repeat(256))).andExpect(status().isBadRequest());
    }

    @Test
    void listsNoBookWhenLibraryIsEmpty() throws Exception {
        expectJson(mvc.perform(get("/books")).andExpect(status().isOk()), "[]");
    }

    @Test
    void listsBooks() throws Exception {
        long dune = createBook("Dune", "Frank Herbert");
        long emma = createBook("Emma", "Jane Austen");
        borrow(emma, "Alice");

        expectJson(mvc.perform(get("/books")).andExpect(status().isOk()), """
                [{"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true},
                 {"id": %d, "title": "Emma", "author": "Jane Austen", "available": false}]""".formatted(dune, emma));
    }

    @Test
    void getsBook() throws Exception {
        long id = createBook("Dune", "Frank Herbert");

        expectJson(mvc.perform(get("/books/{id}", id)).andExpect(status().isOk()), """
                {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}""".formatted(id));
    }

    @Test
    void getsUnknownBook() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        ResultActions result = borrow(bookId, "Alice").andExpect(status().isCreated());

        expectJson(result, """
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": false}""".formatted(id(result), bookId));
        expectAvailable(bookId, false);
    }

    @Test
    void rejectsBorrowingBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice");

        borrow(bookId, "Bob").andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void rejectsBorrowingUnknownBook() throws Exception {
        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}", "{\"borrower\": null}"})
    void rejectsInvalidBorrower(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isBadRequest());

        expectAvailable(bookId, true);
    }

    @Test
    void returnsBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = id(borrow(bookId, "Alice"));

        expectJson(giveBack(loanId).andExpect(status().isOk()), """
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": true}""".formatted(loanId, bookId));

        expectAvailable(bookId, true);
        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void rejectsReturningLoanTwice() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = id(borrow(bookId, "Alice"));
        giveBack(loanId);
        borrow(bookId, "Bob");

        giveBack(loanId).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void rejectsReturningUnknownLoan() throws Exception {
        giveBack(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void lendsBookOnceWhenBorrowedConcurrently() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        int threads = 8;
        CyclicBarrier start = new CyclicBarrier(threads);
        Callable<Integer> borrowing = () -> {
            start.await();
            return borrow(bookId, "Alice").andReturn().getResponse().getStatus();
        };

        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            for (Future<Integer> status : executor.invokeAll(Collections.nCopies(threads, borrowing))) {
                statuses.add(status.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    private long createBook(String title, String author) throws Exception {
        return id(postJson("/books", """
                {"title": "%s", "author": "%s"}""".formatted(title, author)).andExpect(status().isCreated()));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower));
    }

    private ResultActions giveBack(long loanId) throws Exception {
        return mvc.perform(post("/loans/{id}/return", loanId));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /** Strict comparison: no other field is allowed. */
    private static void expectJson(ResultActions result, String expected) throws Exception {
        result.andExpect(content().json(expected, JsonCompareMode.STRICT));
    }

    private static long id(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
