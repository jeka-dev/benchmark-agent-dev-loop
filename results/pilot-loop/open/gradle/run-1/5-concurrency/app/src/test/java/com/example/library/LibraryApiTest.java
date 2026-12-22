package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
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
import java.util.concurrent.CyclicBarrier;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Exercises the HTTP contract through the full stack, down to the H2 database. */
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
        "{\"author\": \"Frank Herbert\"}",
        "{\"title\": null, \"author\": \"Frank Herbert\"}",
        "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
        "{\"title\": \"Dune\"}",
        "{\"title\": \"Dune\", \"author\": \"\"}",
        "{}"
    })
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void namesTheMissingValues() throws Exception {
        postJson("/books", "{}")
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.detail").value("author must not be blank, title must not be blank"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", ""})
    void rejectsMalformedBook(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void blankValueOutweighsTooLongOne() throws Exception {
        postJson("/books", """
                {"title": "%s", "author": " "}""".formatted("x".repeat(256)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsTitleTooLongForTheDatabase() throws Exception {
        postJson("/books", """
                {"title": "%s", "author": "Frank Herbert"}""".formatted("x".repeat(256)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsNoBooksWhenLibraryIsEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listsAllBooks() throws Exception {
        createBook("Dune");
        createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].title").value("Emma"));
    }

    @Test
    void getsBookById() throws Exception {
        long id = createBook("Dune");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune");

        borrow(bookId, "Alice")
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
        borrow(bookId, "Alice").andExpect(status().isCreated());

        borrow(bookId, "Bob").andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void cannotBorrowMoreThanThreeBooksAtOnceWhateverTheCaseOfTheName() throws Exception {
        borrow(createBook("Book 1"), "Zoë").andExpect(status().isCreated());
        borrow(createBook("Book 2"), "ZOË").andExpect(status().isCreated());
        borrow(createBook("Book 3"), "zoë").andExpect(status().isCreated());
        long fourth = createBook("Book 4");

        borrow(fourth, "zOË").andExpect(status().isConflict());

        expectAvailable(fourth, true);
        assertThat(loans.count()).isEqualTo(3);
        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningBookMakesRoomForExactlyOneMore() throws Exception {
        long firstLoan = idOf(borrow(createBook("Book 1"), "Alice"));
        borrow(createBook("Book 2"), "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 3"), "Alice").andExpect(status().isCreated());
        long fourth = createBook("Book 4");
        borrow(fourth, "Alice").andExpect(status().isConflict());

        returnLoan(firstLoan).andExpect(status().isOk());

        borrow(fourth, "alice").andExpect(status().isCreated());
        borrow(createBook("Book 5"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void unknownBookIsNotFoundEvenForBorrowerAtTheLimit() throws Exception {
        for (int i = 1; i <= 3; i++) {
            borrow(createBook("Book " + i), "Alice").andExpect(status().isCreated());
        }

        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId, "Alice"));

        returnLoan(loanId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        expectAvailable(bookId, true);
        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningOldLoanAgainDoesNotReleaseTheCurrentOne() throws Exception {
        long bookId = createBook("Dune");
        long oldLoanId = idOf(borrow(bookId, "Alice"));
        returnLoan(oldLoanId).andExpect(status().isOk());
        borrow(bookId, "Bob").andExpect(status().isCreated());

        returnLoan(oldLoanId).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        returnLoan(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        int rounds = 30;
        int borrowers = 16;
        List<Integer> oneCreatedOthersConflict = new ArrayList<>(Collections.nCopies(borrowers, 409));
        oneCreatedOthersConflict.set(0, 201);

        // A race does not show every time, hence the many rounds.
        for (int round = 1; round <= rounds; round++) {
            long bookId = createBook("Book " + round);

            List<Integer> statuses = concurrently(borrowers, i -> borrow(bookId, "Borrower " + bookId + "-" + i));

            assertThat(statuses).as("statuses in round %d", round)
                    .containsExactlyInAnyOrderElementsOf(oneCreatedOthersConflict);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
        }
    }

    @Test
    void concurrentLoansOfDifferentBooksCannotExceedTheLimit() throws Exception {
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(createBook("Book " + i));
        }

        List<Integer> statuses = concurrently(8, i -> borrow(bookIds.get(i), i % 2 == 0 ? "alice" : "ALICE"));

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses).filteredOn(status -> status == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    private interface Request {
        ResultActions send(int index) throws Exception;
    }

    /** Sends requests all at the same time and returns their statuses. */
    private static List<Integer> concurrently(int count, Request request) throws Exception {
        CyclicBarrier start = new CyclicBarrier(count);
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(count)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                int index = i;
                results.add(executor.submit(() -> {
                    start.await();
                    return request.send(index).andReturn().getResponse().getStatus();
                }));
            }
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", """
                {"title": "%s", "author": "Some Author"}""".formatted(title)));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower));
    }

    private ResultActions returnLoan(long loanId) throws Exception {
        return mvc.perform(post("/loans/{id}/return", loanId));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }

    private static long idOf(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }
}
