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
    void listIsEmptyWhenThereAreNoBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void createsAndReadsBook() throws Exception {
        long id = createBook("Dune", "Frank Herbert");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void listsAllBooks() throws Exception {
        createBook("Dune", "Frank Herbert");
        createBook("Emma", "Jane Austen");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].title").value("Emma"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"title\": \"Dune\"}",
        "{\"author\": \"Frank Herbert\"}",
        "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
        "{\"title\": \"Dune\", \"author\": \"\"}",
        "{\"title\": null, \"author\": \"Frank Herbert\"}"
    })
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void blankValueWinsOverTooLongValue() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \"\"}".formatted("x".repeat(256)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsTitleTooLongToStore() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \"A\"}".formatted("x".repeat(256)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowingMakesBookUnavailable() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        borrow(bookId, "Alice")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));

        assertAvailable(bookId, false);
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice").andExpect(status().isCreated());

        borrow(bookId, "Bob").andExpect(status().isConflict());
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        assertAvailable(bookId, true);
    }

    @Test
    void returningMakesBookAvailableAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = idOf(borrow(bookId, "Alice"));

        returnLoan(loanId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        assertAvailable(bookId, true);
        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningTwiceConflictsAndLeavesTheNextLoanUntouched() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = idOf(borrow(bookId, "Alice"));
        returnLoan(loanId).andExpect(status().isOk());
        borrow(bookId, "Bob").andExpect(status().isCreated());

        returnLoan(loanId).andExpect(status().isConflict());

        assertAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        returnLoan(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfManyConcurrentBorrowersGetsTheBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String borrower = "Borrower " + i;
            requests.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(requests);

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooksWhateverTheCaseOfTheName() throws Exception {
        borrow(createBook("Book 1", "A"), "Zoé").andExpect(status().isCreated());
        borrow(createBook("Book 2", "A"), "zoé").andExpect(status().isCreated());
        borrow(createBook("Book 3", "A"), "ZOÉ").andExpect(status().isCreated());
        long fourth = createBook("Book 4", "A");

        borrow(fourth, "zOé").andExpect(status().isConflict());

        assertAvailable(fourth, true);
        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningABookMakesRoomForAnotherLoan() throws Exception {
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
    void concurrentLoansCannotExceedTheLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "A");
            requests.add(() -> borrow(bookId, "Alice").andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(requests);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses).filteredOn(status -> status == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    private static List<Integer> runConcurrently(List<Callable<Integer>> requests) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(requests.size())) {
            for (Future<Integer> result : executor.invokeAll(requests)) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    @Test
    void responsesContainExactlyTheDocumentedFields() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        ResultActions loan = borrow(bookId, "Alice");

        loan.andExpect(content().json("""
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": false}
                """.formatted(idOf(loan), bookId), JsonCompareMode.STRICT));
        mvc.perform(get("/books/{id}", bookId)).andExpect(content().json("""
                {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": false}
                """.formatted(bookId), JsonCompareMode.STRICT));
    }

    private long createBook(String title, String author) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"%s\", \"author\": \"%s\"}".formatted(title, author))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.author").value(author))
                .andExpect(jsonPath("$.available").value(true)));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"%s\"}".formatted(borrower));
    }

    private ResultActions returnLoan(long loanId) throws Exception {
        return mvc.perform(post("/loans/{id}/return", loanId));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void assertAvailable(long bookId, boolean expected) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(expected));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
