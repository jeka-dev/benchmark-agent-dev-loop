package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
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

/** Exercises the HTTP contract through the whole stack, down to the H2 database. */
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
    void createsBook() throws Exception {
        postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\"}",
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}"
    })
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void namesTheMissingValues() throws Exception {
        postJson("/books", "{}")
                .andExpect(jsonPath("$.detail").value("author must not be blank, title must not be blank"));
    }

    @Test
    void missingValuePrevailsOverOtherInvalidValues() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \"\"}".formatted("x".repeat(256)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTitleTooLongForTheDatabase() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \"A\"}".formatted("x".repeat(256)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsNoBooksWhenEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listsAllBooks() throws Exception {
        long dune = createBook("Dune");
        long emma = createBook("Emma");
        borrow(emma);

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].available").value(false));
    }

    @Test
    void getsBook() throws Exception {
        long id = createBook("Dune");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Some Author"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));

        expectAvailable(bookId, false);
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune");
        borrow(bookId);

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}")
                .andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", "{\"borrower\": \"Alice\"}")
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune");
        long loanId = borrow(bookId);

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        expectAvailable(bookId, true);
        assertThat(borrow(bookId)).isNotEqualTo(loanId);
    }

    @Test
    void cannotReturnLoanTwice() throws Exception {
        long bookId = createBook("Dune");
        long firstLoan = borrow(bookId);
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(bookId);

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isConflict());

        // The second, still active loan must not be affected.
        expectAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooks() throws Exception {
        borrow(createBook("Book 1"), "Alice");
        borrow(createBook("Book 2"), "ALICE");
        borrow(createBook("Book 3"), "alice");
        long fourth = createBook("Book 4");

        postJson("/books/" + fourth + "/loans", "{\"borrower\": \"aLiCe\"}").andExpect(status().isConflict());

        expectAvailable(fourth, true);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void borrowerLimitIgnoresCaseOfAccentedLetters() throws Exception {
        borrow(createBook("Book 1"), "Zoé");
        borrow(createBook("Book 2"), "ZOÉ");
        borrow(createBook("Book 3"), "zoé");

        postJson("/books/" + createBook("Book 4") + "/loans", "{\"borrower\": \"ZoÉ\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void borrowerLimitDoesNotAffectOtherBorrowers() throws Exception {
        for (int i = 1; i <= 3; i++) {
            borrow(createBook("Book " + i), "Alice");
        }

        borrow(createBook("Book 4"), "Bob");
    }

    @Test
    void returningBookMakesRoomForAnotherOne() throws Exception {
        long firstLoan = borrow(createBook("Book 1"), "Alice");
        borrow(createBook("Book 2"), "Alice");
        borrow(createBook("Book 3"), "Alice");
        long fourth = createBook("Book 4");
        long fifth = createBook("Book 5");
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());

        borrow(fourth, "Alice");

        postJson("/books/" + fifth + "/loans", "{\"borrower\": \"Alice\"}").andExpect(status().isConflict());
    }

    @Test
    void onlyOneOfSeveralConcurrentBorrowersGetsTheBook() throws Exception {
        long bookId = createBook("Dune");

        List<Integer> statuses = concurrently(8, i ->
                postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Borrower %d\"}".formatted(i)));

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void concurrentLoansCannotExceedTheBorrowerLimit() throws Exception {
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(createBook("Book " + i));
        }

        List<Integer> statuses = concurrently(8, i ->
                postJson("/books/" + bookIds.get(i) + "/loans", "{\"borrower\": \"Alice\"}"));

        assertThat(statuses).containsExactlyInAnyOrder(201, 201, 201, 409, 409, 409, 409, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void onlyOneOfSeveralConcurrentReturnsSucceeds() throws Exception {
        long loanId = borrow(createBook("Dune"));

        List<Integer> statuses = concurrently(8, i -> mvc.perform(post("/loans/{id}/return", loanId)));

        assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
    }

    private interface IndexedRequest {
        ResultActions perform(int index) throws Exception;
    }

    /** Sends the requests at the same time, and returns their statuses. */
    private static List<Integer> concurrently(int count, IndexedRequest request) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(count)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                int index = i;
                results.add(executor.submit(() -> {
                    start.await();
                    return request.perform(index).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"%s\", \"author\": \"Some Author\"}".formatted(title)));
    }

    private long borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return idOf(postJson("/books/" + bookId + "/loans", "{\"borrower\": \"%s\"}".formatted(borrower)));
    }

    private static long idOf(ResultActions created) throws Exception {
        String body = created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }
}
