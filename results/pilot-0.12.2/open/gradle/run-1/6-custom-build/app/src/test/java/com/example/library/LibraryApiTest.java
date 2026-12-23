package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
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
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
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
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void blankValueTakesPrecedenceOverTooLongOne() throws Exception {
        postJson("/books", """
                {"title": "%s", "author": ""}""".formatted("x".repeat(256)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsTitleTooLongToBeStored() throws Exception {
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
                .andExpect(jsonPath("$[*].title", contains("Dune", "Emma")));
    }

    @Test
    void getsBookById() throws Exception {
        long id = createBook("Dune");

        getBook(id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void returns404ForUnknownBook() throws Exception {
        getBook(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void borrowingMakesBookUnavailable() throws Exception {
        long bookId = createBook("Dune");

        borrow(bookId, "Alice")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));

        getBook(bookId).andExpect(jsonPath("$.available").value(false));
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
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}", "{\"borrower\": null}"})
    void rejectsLoanWithoutBorrower(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        getBook(bookId).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void returningMakesBookAvailableAndBorrowableAgain() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId, "Alice"));

        returnLoan(loanId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        getBook(bookId).andExpect(jsonPath("$.available").value(true));
        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningTwiceConflictsAndLeavesTheNextLoanUntouched() throws Exception {
        long bookId = createBook("Dune");
        long firstLoan = idOf(borrow(bookId, "Alice"));
        returnLoan(firstLoan).andExpect(status().isOk());
        borrow(bookId, "Bob").andExpect(status().isCreated());

        returnLoan(firstLoan).andExpect(status().isConflict());

        getBook(bookId).andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        returnLoan(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfManyConcurrentBorrowersGetsTheBook() throws Exception {
        long bookId = createBook("Dune");
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            String borrower = "Borrower " + i;
            attempts.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(attempts);

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void cannotHaveMoreThanThreeBooksOnLoanIgnoringCase() throws Exception {
        borrow(createBook("Book 1"), "Zoé").andExpect(status().isCreated());
        borrow(createBook("Book 2"), "zoé").andExpect(status().isCreated());
        borrow(createBook("Book 3"), "ZOÉ").andExpect(status().isCreated());
        long fourth = createBook("Book 4");

        borrow(fourth, "zOÉ").andExpect(status().isConflict());

        getBook(fourth).andExpect(jsonPath("$.available").value(true));
        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningABookMakesRoomForAnotherLoan() throws Exception {
        long firstLoan = idOf(borrow(createBook("Book 1"), "Alice"));
        borrow(createBook("Book 2"), "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 3"), "Alice").andExpect(status().isCreated());
        long fourth = createBook("Book 4");
        borrow(fourth, "Alice").andExpect(status().isConflict());

        returnLoan(firstLoan).andExpect(status().isOk());

        borrow(fourth, "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 5"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void concurrentLoansCannotExceedTheLimit() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            long bookId = createBook("Book " + i);
            attempts.add(() -> borrow(bookId, "Alice").andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(attempts);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses).filteredOn(status -> status == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    private static List<Integer> runConcurrently(List<Callable<Integer>> attempts) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> result : executor.invokeAll(attempts)) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", """
                {"title": "%s", "author": "Some Author"}""".formatted(title))
                .andExpect(status().isCreated()));
    }

    private ResultActions getBook(long id) throws Exception {
        return mvc.perform(get("/books/{id}", id));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower));
    }

    private ResultActions returnLoan(long loanId) throws Exception {
        return mvc.perform(post("/loans/{id}/return", loanId));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
