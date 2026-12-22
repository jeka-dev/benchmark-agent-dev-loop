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
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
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

    // --- books ---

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
            "{\"title\": \"\", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"   \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\"}",
            "{\"title\": \"Dune\", \"author\": null}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": \"Dune\", \"author\": \"   \"}",
            "{}"
    })
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().is(422));

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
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
        long dune = createBook("Dune", "Frank Herbert");
        long emma = createBook("Emma", "Jane Austen");
        borrow(emma, "Alice");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].author").value("Frank Herbert"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].available").value(false));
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
    void returnsNotFoundForUnknownBook() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", ""})
    void rejectsUnreadableBook(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void reportsBlankValueRatherThanTooLongOne() throws Exception {
        postJson("/books", """
                {"title": " ", "author": "%s"}""".formatted("x".repeat(256)))
                .andExpect(status().is(422));
    }

    // --- loans ---

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", """
                {"borrower": "Alice"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));

        expectAvailable(bookId, false);
    }

    @Test
    void rejectsBorrowingBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice");

        postJson("/books/" + bookId + "/loans", """
                {"borrower": "Bob"}""")
                .andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void rejectsBorrowingUnknownBook() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", """
                {"borrower": "Alice"}""")
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().is(422));

        expectAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));
        expectAvailable(bookId, true);

        assertThat(borrow(bookId, "Bob")).isNotEqualTo(loanId);
        expectAvailable(bookId, false);
    }

    @Test
    void rejectsReturningLoanTwiceWithoutAffectingCurrentLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrow(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void rejectsReturningUnknownLoan() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfSeveralConcurrentRequestsSucceeds() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        assertThat(concurrently(8, () -> postJson("/books/" + bookId + "/loans", """
                {"borrower": "Alice"}""").andReturn().getResponse().getStatus()))
                .containsOnlyOnce(201)
                .containsOnly(201, 409);
        assertThat(loans.count()).isEqualTo(1);

        long loanId = loans.findAll().getFirst().getId();
        assertThat(concurrently(8, () -> mvc.perform(post("/loans/{id}/return", loanId))
                .andReturn().getResponse().getStatus()))
                .containsOnlyOnce(200)
                .containsOnly(200, 409);
    }

    @Test
    void rejectsUnreadableLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", "").andExpect(status().isBadRequest());

        expectAvailable(bookId, true);
    }

    @Test
    void limitsBorrowerToThreeBooksAtTheSameTime() throws Exception {
        long firstLoan = borrow(createBook("Book 1", "Author"), "Élodie");
        borrow(createBook("Book 2", "Author"), "élodie");
        borrow(createBook("Book 3", "Author"), "ÉLODIE");
        long fourthBook = createBook("Book 4", "Author");

        postJson("/books/" + fourthBook + "/loans", """
                {"borrower": "éLODIE"}""")
                .andExpect(status().isConflict());
        expectAvailable(fourthBook, true);
        assertThat(loans.count()).isEqualTo(3);

        // Returning a book makes room for exactly one other
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourthBook, "Élodie");
        postJson("/books/" + createBook("Book 5", "Author") + "/loans", """
                {"borrower": "Élodie"}""")
                .andExpect(status().isConflict());
    }

    @Test
    void countsLoansOfEachBorrowerSeparately() throws Exception {
        for (int i = 1; i <= 3; i++) {
            borrow(createBook("Book " + i, "Author"), "Alice");
        }

        borrow(createBook("Book 4", "Author"), "Bob");
    }

    @Test
    void enforcesLimitOnConcurrentRequests() throws Exception {
        Queue<Long> bookIds = new ConcurrentLinkedQueue<>();
        for (int i = 1; i <= 8; i++) {
            bookIds.add(createBook("Book " + i, "Author"));
        }

        List<Integer> statuses = concurrently(8, () -> postJson("/books/" + bookIds.remove() + "/loans", """
                {"borrower": "Alice"}""").andReturn().getResponse().getStatus());

        assertThat(statuses).containsExactlyInAnyOrder(201, 201, 201, 409, 409, 409, 409, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    // --- helpers ---

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title, String author) throws Exception {
        return createdId(postJson("/books", """
                {"title": "%s", "author": "%s"}""".formatted(title, author)));
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return createdId(postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower)));
    }

    private static long createdId(ResultActions result) throws Exception {
        String json = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(json, "$.id").longValue();
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }

    private static List<Integer> concurrently(int count, Callable<Integer> request) throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(count)) {
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : executor.invokeAll(Collections.nCopies(count, request))) {
                statuses.add(future.get());
            }
            return statuses;
        }
    }
}
