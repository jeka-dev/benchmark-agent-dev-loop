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
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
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
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "", "[]"})
    void rejectsMalformedBook(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void blankValuePrevailsOverTooLongOne() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Missing or blank: author"));
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"Someone\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsNoBookWhenEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listsAllBooks() throws Exception {
        long dune = createBook("Dune", "Frank Herbert");
        long emma = createBook("Emma", "Jane Austen");
        borrow(dune, "Alice");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].available").value(false))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].title").value("Emma"))
                .andExpect(jsonPath("$[1].author").value("Jane Austen"))
                .andExpect(jsonPath("$[1].available").value(true));
    }

    @Test
    void getsBook() throws Exception {
        long id = createBook("Dune", "Frank Herbert");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postLoan(bookId, "Alice")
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
        borrow(bookId, "Alice");

        postLoan(bookId, "Bob").andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        postLoan(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}", "{\"borrower\": null}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    /** Repeated, as a race may need several attempts to show up. */
    @RepeatedTest(30)
    void onlyOneOfConcurrentBorrowersGetsTheBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        List<Callable<Integer>> borrowings = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            String borrower = "Borrower " + i;
            borrowings.add(() -> postLoan(bookId, borrower).andReturn().getResponse().getStatus());
        }

        assertThat(runTogether(borrowings)).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
        expectAvailable(bookId, false);
    }

    @Test
    void cannotHaveMoreThanThreeBooksOnLoan() throws Exception {
        borrow(createBook("Book 1", "A"), "Alice");
        borrow(createBook("Book 2", "A"), "ALICE");
        borrow(createBook("Book 3", "A"), "alice");
        long fourth = createBook("Book 4", "A");

        postLoan(fourth, "aLiCe").andExpect(status().isConflict());

        expectAvailable(fourth, true);
        assertThat(loans.count()).isEqualTo(3);
        borrow(fourth, "Bob");
    }

    @Test
    void ignoresCaseOfAccentedBorrowerNames() throws Exception {
        for (int i = 1; i <= 3; i++) {
            borrow(createBook("Book " + i, "A"), "Zoé");
        }

        postLoan(createBook("Book 4", "A"), "ZOÉ").andExpect(status().isConflict());
    }

    @Test
    void returningBookMakesRoomForAnotherOne() throws Exception {
        long firstLoan = borrow(createBook("Book 1", "A"), "Alice");
        borrow(createBook("Book 2", "A"), "Alice");
        borrow(createBook("Book 3", "A"), "Alice");
        long fourth = createBook("Book 4", "A");
        postLoan(fourth, "Alice").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());

        borrow(fourth, "alice");
        postLoan(createBook("Book 5", "A"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void unknownBookIsNotFoundEvenWhenLoanLimitIsReached() throws Exception {
        for (int i = 1; i <= 3; i++) {
            borrow(createBook("Book " + i, "A"), "Alice");
        }

        postLoan(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowingsCannotExceedLoanLimit() throws Exception {
        List<Callable<Integer>> borrowings = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "A");
            borrowings.add(() -> postLoan(bookId, "Alice").andReturn().getResponse().getStatus());
        }

        assertThat(runTogether(borrowings)).containsExactlyInAnyOrder(201, 201, 201, 409, 409, 409, 409, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void returnsBookThatCanBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        expectAvailable(bookId, true);
        assertThat(borrow(bookId, "Bob")).isNotEqualTo(loanId);
    }

    @Test
    void cannotReturnLoanTwice() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrow(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    private static List<Integer> runTogether(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Callable<Integer>> synchronizedRequests = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            synchronizedRequests.add(() -> {
                start.await();
                return request.call();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
            for (Future<Integer> result : executor.invokeAll(synchronizedRequests)) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions postLoan(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private long createBook(String title, String author) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"" + author + "\"}")
                .andExpect(status().isCreated()));
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return idOf(postLoan(bookId, borrower).andExpect(status().isCreated()));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

}
