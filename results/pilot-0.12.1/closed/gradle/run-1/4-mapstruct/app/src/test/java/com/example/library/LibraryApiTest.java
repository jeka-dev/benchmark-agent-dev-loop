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
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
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
    void listIsEmptyWithoutBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", JsonCompareMode.STRICT));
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
            "{\"author\": \"A\"}",
            "{\"title\": \"T\"}",
            "{\"title\": \"  \", \"author\": \"A\"}",
            "{\"title\": \"T\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"A\"}"
    })
    void missingOrBlankBookValueIsUnprocessable(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", ""})
    void unreadableBookIsBadRequest(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void tooLongTitleIsBadRequest() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void blankValueTakesPrecedenceOverTooLongOne() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \" \"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void listsAllBooks() throws Exception {
        long first = createBook("Dune", "Frank Herbert");
        long second = createBook("Emma", "Jane Austen");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true},
                         {"id": %d, "title": "Emma", "author": "Jane Austen", "available": true}]
                        """.formatted(first, second), JsonCompareMode.STRICT));
    }

    @Test
    void getsBookById() throws Exception {
        long id = createBook("Dune", "Frank Herbert");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}
                        """.formatted(id), JsonCompareMode.STRICT));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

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
        long bookId = createBook("Dune", "Frank Herbert");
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
    void missingOrBlankBorrowerIsUnprocessable(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        expectAvailable(bookId, true);
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooksWhateverTheCaseOfTheName() throws Exception {
        borrow(createBook("Book 1", "A"), "Zoé").andExpect(status().isCreated());
        borrow(createBook("Book 2", "A"), "zoé").andExpect(status().isCreated());
        borrow(createBook("Book 3", "A"), "ZOÉ").andExpect(status().isCreated());
        long fourth = createBook("Book 4", "A");

        borrow(fourth, "zOÉ").andExpect(status().isConflict());
        expectAvailable(fourth, true);
        assertThat(loans.count()).isEqualTo(3);

        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningBookMakesRoomForExactlyOneMore() throws Exception {
        long firstLoan = idOf(borrow(createBook("Book 1", "A"), "Alice"));
        borrow(createBook("Book 2", "A"), "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 3", "A"), "Alice").andExpect(status().isCreated());
        long fourth = createBook("Book 4", "A");
        borrow(fourth, "Alice").andExpect(status().isConflict());

        returnLoan(firstLoan).andExpect(status().isOk());

        borrow(fourth, "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 5", "A"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void returnsLoanAndBookCanBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = idOf(borrow(bookId, "Alice"));

        returnLoan(loanId)
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "bookId": %d, "borrower": "Alice", "returned": true}
                        """.formatted(loanId, bookId), JsonCompareMode.STRICT));
        expectAvailable(bookId, true);

        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningTwiceConflictsAndDoesNotAffectNewLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = idOf(borrow(bookId, "Alice"));
        returnLoan(loanId).andExpect(status().isOk());
        borrow(bookId, "Bob").andExpect(status().isCreated());

        returnLoan(loanId).andExpect(status().isConflict());
        expectAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        returnLoan(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfManyConcurrentBorrowersGetsTheBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        List<Callable<ResultActions>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String borrower = "borrower-" + i;
            attempts.add(() -> borrow(bookId, borrower));
        }

        List<Integer> statuses = runConcurrently(attempts);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void concurrentRequestsCannotExceedTheLoanLimit() throws Exception {
        List<Callable<ResultActions>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "A");
            String borrower = i % 2 == 0 ? "alice" : "ALICE";
            attempts.add(() -> borrow(bookId, borrower));
        }

        List<Integer> statuses = runConcurrently(attempts);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses.stream().filter(status -> status == 201)).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    /** Starts all requests at the same moment and returns their HTTP statuses. */
    private static List<Integer> runConcurrently(List<Callable<ResultActions>> requests) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(requests.size())) {
            List<Future<Integer>> results = new ArrayList<>();
            for (Callable<ResultActions> request : requests) {
                results.add(executor.submit(() -> {
                    start.await();
                    return request.call().andReturn().getResponse().getStatus();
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

    private long createBook(String title, String author) throws Exception {
        return idOf(postJson("/books", """
                {"title": "%s", "author": "%s"}""".formatted(title, author)).andExpect(status().isCreated()));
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
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
