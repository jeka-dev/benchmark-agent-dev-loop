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
    void createsBook() throws Exception {
        postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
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
            "{\"title\": null, \"author\": \"A\"}",
            "{\"title\": \"  \", \"author\": \"A\"}",
            "{\"title\": \"T\", \"author\": \"\"}"
    })
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void missingValuePrevailsOverTooLongValue() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \"\"}".formatted("x".repeat(256)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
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
    void listsBooks() throws Exception {
        long first = createBook("Dune");
        long second = createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].id").value(second))
                .andExpect(jsonPath("$[1].title").value("Emma"));
    }

    @Test
    void getsBook() throws Exception {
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
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId, "Alice"));

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        expectAvailable(bookId, true);
        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningOldLoanTwiceDoesNotAffectCurrentLoan() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId, "Alice"));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrow(bookId, "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfManyConcurrentBorrowersGetsTheBook() throws Exception {
        long bookId = createBook("Dune");
        int borrowers = 8;
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < borrowers; i++) {
            String borrower = "Borrower " + i;
            requests.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(requests);

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooksIgnoringCase() throws Exception {
        borrow(createBook("One"), "Élise").andExpect(status().isCreated());
        long secondLoan = idOf(borrow(createBook("Two"), "élise").andExpect(status().isCreated()));
        borrow(createBook("Three"), "ÉLISE").andExpect(status().isCreated());
        long fourth = createBook("Four");

        borrow(fourth, "éLiSe").andExpect(status().isConflict());

        expectAvailable(fourth, true);
        borrow(createBook("Five"), "Bob").andExpect(status().isCreated());

        // Returning a book makes room for exactly one more.
        mvc.perform(post("/loans/{id}/return", secondLoan)).andExpect(status().isOk());
        borrow(fourth, "éLiSe").andExpect(status().isCreated());
        borrow(createBook("Six"), "Élise").andExpect(status().isConflict());
    }

    @Test
    void borrowerAtTheLimitStillGetsNotFoundForUnknownBook() throws Exception {
        for (String title : List.of("One", "Two", "Three")) {
            borrow(createBook(title), "Alice").andExpect(status().isCreated());
        }

        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsCannotExceedTheLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i);
            String borrower = i % 2 == 0 ? "Alice" : "ALICE";
            requests.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(requests);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses).filteredOn(status -> status == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    private static List<Integer> runConcurrently(List<Callable<Integer>> requests) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(requests.size())) {
            for (Future<Integer> response : executor.invokeAll(requests)) {
                statuses.add(response.get());
            }
        }
        return statuses;
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"%s\"}".formatted(borrower));
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"%s\", \"author\": \"Someone\"}".formatted(title))
                .andExpect(status().isCreated()));
    }

    private static long idOf(ResultActions response) throws Exception {
        Number id = JsonPath.read(response.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }
}
