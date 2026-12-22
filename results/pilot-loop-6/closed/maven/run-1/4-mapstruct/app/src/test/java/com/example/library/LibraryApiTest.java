package com.example.library;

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
    void createsABook() throws Exception {
        String body = postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn().getResponse().getContentAsString();

        expectBook(idOf(body), true);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "{\"title\": \"\", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"   \"}"
    })
    void rejectsABookWithAMissingValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{not json", ""})
    void rejectsMalformedJson(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void acceptsVeryLongText() throws Exception {
        String title = "x".repeat(5_000);

        String body = postJson("/books", "{\"title\": \"%s\", \"author\": \"A\"}".formatted(title))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        mvc.perform(get("/books/{id}", idOf(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(title));
    }

    @Test
    void listsNothingWhenEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", JsonCompareMode.STRICT));
    }

    @Test
    void listsAllBooks() throws Exception {
        long first = createBook();
        long second = createBook();
        borrow(first);

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": %d, "title": "Dune", "author": "Frank Herbert", "available": false},
                         {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}]
                        """.formatted(first, second), JsonCompareMode.STRICT));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsABook() throws Exception {
        long bookId = createBook();

        String body = postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        assertThat(JsonPath.<Object>read(body, "$")).isEqualTo(JsonPath.<Object>read("""
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": false}
                """.formatted(idOf(body), bookId), "$"));
        expectBook(bookId, false);
    }

    @Test
    void cannotBorrowABookAlreadyOnLoan() throws Exception {
        long bookId = createBook();
        borrow(bookId);

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}").andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void cannotBorrowAnUnknownBook() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", "{\"borrower\": \"Alice\"}").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsAMissingBorrower(String body) throws Exception {
        long bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectBook(bookId, true);
    }

    @Test
    void returnsABookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook();
        long loanId = borrow(bookId);

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "bookId": %d, "borrower": "Alice", "returned": true}
                        """.formatted(loanId, bookId), JsonCompareMode.STRICT));

        expectBook(bookId, true);
        assertThat(borrow(bookId)).isNotEqualTo(loanId);
    }

    @Test
    void returningAnOldLoanTwiceDoesNotFreeABookBorrowedAgain() throws Exception {
        long bookId = createBook();
        long oldLoan = borrow(bookId);
        mvc.perform(post("/loans/{id}/return", oldLoan)).andExpect(status().isOk());
        borrow(bookId);

        mvc.perform(post("/loans/{id}/return", oldLoan)).andExpect(status().isConflict());

        expectBook(bookId, false);
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfManyConcurrentBorrowersGetsTheBook() throws Exception {
        long bookId = createBook();
        int borrowers = 8;
        Callable<Integer> attempt = () -> postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}")
                .andReturn().getResponse().getStatus();

        List<Integer> statuses = runConcurrently(Collections.nCopies(borrowers, attempt));

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void cannotBorrowMoreThanThreeBooksAtTheSameTime() throws Exception {
        borrow(createBook(), "Zoé");
        borrow(createBook(), "ZOÉ");
        borrow(createBook(), "zoé");
        long fourth = createBook();

        postLoan(fourth, "zOé").andExpect(status().isConflict());

        expectBook(fourth, true);
        assertThat(loans.count()).isEqualTo(3);
        borrow(fourth, "Bob");
    }

    @Test
    void returningABookMakesRoomForAnotherLoan() throws Exception {
        long loanId = borrow(createBook());
        borrow(createBook());
        borrow(createBook());
        long fourth = createBook();
        postLoan(fourth, "Alice").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());

        borrow(fourth);
        postLoan(createBook(), "Alice").andExpect(status().isConflict());
    }

    @Test
    void concurrentLoansOfDifferentBooksDoNotExceedTheLimit() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook();
            attempts.add(() -> postLoan(bookId, "Alice").andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(attempts);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses.stream().filter(s -> s == 201)).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    private static List<Integer> runConcurrently(List<Callable<Integer>> attempts) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(attempts.size())) {
            for (Future<Integer> result : executor.invokeAll(attempts)) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private ResultActions postLoan(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"%s\"}".formatted(borrower));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook() throws Exception {
        return idOf(postJson("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private long borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return idOf(postLoan(bookId, borrower)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private void expectBook(long id, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": %b}
                        """.formatted(id, available), JsonCompareMode.STRICT));
    }

    private static long idOf(String json) {
        return JsonPath.<Number>read(json, "$.id").longValue();
    }
}
