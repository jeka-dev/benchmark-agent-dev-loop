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

    // --- Books ---

    @Test
    void createsBook() throws Exception {
        String body = postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn().getResponse().getContentAsString();

        mvc.perform(get("/books/{id}", idOf(body)))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}"""
                        .formatted(idOf(body)), JsonCompareMode.STRICT));
    }

    @Test
    void acceptsVeryLongTitle() throws Exception {
        String title = "x".repeat(100_000);

        long id = createBook(title, "Author");

        mvc.perform(get("/books/{id}", id)).andExpect(jsonPath("$.title").value(title));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"author\": \"A\"}",
            "{\"title\": \"T\"}",
            "{\"title\": null, \"author\": \"A\"}",
            "{\"title\": \"\", \"author\": \"A\"}",
            "{\"title\": \"  \", \"author\": \"A\"}",
            "{\"title\": \"T\", \"author\": \"  \"}"
    })
    void rejectsInvalidBook(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", ""})
    void rejectsMalformedBook(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void listsNoBooksWhenLibraryIsEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", JsonCompareMode.STRICT));
    }

    @Test
    void listsAllBooks() throws Exception {
        long dune = createBook("Dune", "Frank Herbert");
        long emma = createBook("Emma", "Jane Austen");
        borrow(emma, "Alice");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true},
                         {"id": %d, "title": "Emma", "author": "Jane Austen", "available": false}]"""
                        .formatted(dune, emma), JsonCompareMode.STRICT));
    }

    @Test
    void returns404ForUnknownBook() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    // --- Loans ---

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        String body = postJson("/books/" + bookId + "/loans", """
                {"borrower": "Alice"}""")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        assertThat(JsonPath.<Object>read(body, "$")).isEqualTo(JsonPath.<Object>read("""
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": false}"""
                .formatted(idOf(body), bookId), "$"));
        expectAvailable(bookId, false);
    }

    @Test
    void rejectsBorrowingBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice");

        postJson("/books/" + bookId + "/loans", """
                {"borrower": "Bob"}""").andExpect(status().isConflict());

        assertThat(loans.count()).isOne();
    }

    @Test
    void returns404WhenBorrowingUnknownBook() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", """
                {"borrower": "Alice"}""").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsInvalidBorrower(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "bookId": %d, "borrower": "Alice", "returned": true}"""
                        .formatted(loanId, bookId), JsonCompareMode.STRICT));
        expectAvailable(bookId, true);

        assertThat(borrow(bookId, "Bob")).isNotEqualTo(loanId);
        expectAvailable(bookId, false);
    }

    @Test
    void rejectsReturningLoanTwiceWithoutReleasingTheNextLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrow(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void returns404WhenReturningUnknownLoan() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void lendsBookOnlyOnceUnderConcurrentRequests() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        Callable<Integer> attempt = () -> postJson("/books/" + bookId + "/loans", """
                {"borrower": "Alice"}""").andReturn().getResponse().getStatus();

        assertThat(runConcurrently(Collections.nCopies(8, attempt)))
                .containsExactlyInAnyOrder(201, 409, 409, 409, 409, 409, 409, 409);
        assertThat(loans.count()).isOne();
    }

    @Test
    void limitsBorrowerToThreeBooksIgnoringCase() throws Exception {
        borrow(createBook("Book 1", "Author"), "Zoé");
        borrow(createBook("Book 2", "Author"), "ZOÉ");
        borrow(createBook("Book 3", "Author"), "zoé");
        long fourth = createBook("Book 4", "Author");

        postJson("/books/" + fourth + "/loans", """
                {"borrower": "zOÉ"}""").andExpect(status().isConflict());

        expectAvailable(fourth, true);
        borrow(fourth, "Bob");
    }

    @Test
    void returningBookMakesRoomForAnotherLoan() throws Exception {
        long firstLoan = borrow(createBook("Book 1", "Author"), "Alice");
        borrow(createBook("Book 2", "Author"), "Alice");
        borrow(createBook("Book 3", "Author"), "Alice");
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());

        borrow(createBook("Book 4", "Author"), "alice");

        postJson("/books/" + createBook("Book 5", "Author") + "/loans", """
                {"borrower": "Alice"}""").andExpect(status().isConflict());
    }

    @Test
    void limitsBorrowerUnderConcurrentRequests() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "Author");
            attempts.add(() -> postJson("/books/" + bookId + "/loans", """
                    {"borrower": "Alice"}""").andReturn().getResponse().getStatus());
        }

        assertThat(runConcurrently(attempts)).containsExactlyInAnyOrder(201, 201, 201, 409, 409, 409, 409, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    // --- Helpers ---

    private static List<Integer> runConcurrently(List<Callable<Integer>> attempts) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(attempts.size())) {
            for (Future<Integer> result : executor.invokeAll(attempts)) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title, String author) throws Exception {
        return idOf(postJson("/books", """
                {"title": "%s", "author": "%s"}""".formatted(title, author))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return idOf(postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }

    private static long idOf(String json) {
        return JsonPath.<Number>read(json, "$.id").longValue();
    }
}
