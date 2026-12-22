package com.example.library;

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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

    // ---- Books

    @Test
    void createBook_returnsCreatedBook() throws Exception {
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
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}"
    })
    void createBook_missingOrBlankValue_returns422(String body) throws Exception {
        postJson("/books", body).andExpect(status().is(422));
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", ""})
    void createBook_malformedBody_returns400(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void createBook_blankAndTooLongValues_returns422() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \" \"}")
                .andExpect(status().is(422))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.detail").value("author must not be blank"));
    }

    @Test
    void createBook_tooLongTitle_returns400() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"Frank Herbert\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listBooks_emptyLibrary_returnsEmptyArray() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listBooks_returnsAllBooks() throws Exception {
        long dune = createBook("Dune", "Frank Herbert");
        long emma = createBook("Emma", "Jane Austen");
        borrow(emma, "Alice");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].available").value(false));
    }

    @Test
    void getBook_returnsBook() throws Exception {
        long id = createBook("Dune", "Frank Herbert");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void getBook_unknown_returns404() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    // ---- Loans

    @Test
    void borrow_returnsLoanAndMakesBookUnavailable() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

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
    void borrow_alreadyOnLoan_returns409() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}").andExpect(status().isConflict());
        assertEquals(1, loans.count());
    }

    @Test
    void borrow_unknownBook_returns404() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", "{\"borrower\": \"Alice\"}").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void borrow_missingOrBlankBorrower_returns422(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().is(422));
        expectAvailable(bookId, true);
    }

    @Test
    void borrow_concurrently_onlyOneSucceeds() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        int requests = 8;
        Callable<Integer> request = () -> postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}")
                .andReturn().getResponse().getStatus();

        List<Integer> statuses = runConcurrently(Collections.nCopies(requests, request));

        assertEquals(1, Collections.frequency(statuses, 201), statuses::toString);
        assertEquals(requests - 1, Collections.frequency(statuses, 409), statuses::toString);
        assertEquals(1, loans.count());
    }

    @Test
    void borrow_sameBookBySeveralPeopleAtTheSameMoment_onlyOneSucceeds() throws Exception {
        int people = 16;
        for (int round = 0; round < 100; round++) {
            long bookId = createBook("Book " + round, "Author");
            CyclicBarrier start = new CyclicBarrier(people);
            List<Callable<Integer>> requests = new ArrayList<>();
            for (int i = 0; i < people; i++) {
                String borrower = "Person " + round + "-" + i;
                requests.add(() -> {
                    start.await();
                    return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}")
                            .andReturn().getResponse().getStatus();
                });
            }

            List<Integer> statuses = runConcurrently(requests);

            String message = "Round " + round + ": " + statuses;
            assertEquals(1, Collections.frequency(statuses, 201), message);
            assertEquals(people - 1, Collections.frequency(statuses, 409), message);
            assertEquals(round + 1, loans.count(), message);
            expectAvailable(bookId, false);
        }
    }

    @Test
    void borrow_fourthBook_returns409UntilOneIsReturned() throws Exception {
        long firstLoan = borrow(createBook("Book 1", "Author"), "Alice");
        borrow(createBook("Book 2", "Author"), "ALICE");
        borrow(createBook("Book 3", "Author"), "alice");
        long fourthBook = createBook("Book 4", "Author");

        postJson("/books/" + fourthBook + "/loans", "{\"borrower\": \"aLiCe\"}").andExpect(status().isConflict());
        expectAvailable(fourthBook, true);
        assertEquals(3, loans.count());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        postJson("/books/" + fourthBook + "/loans", "{\"borrower\": \"aLiCe\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.borrower").value("aLiCe"));

        long fifthBook = createBook("Book 5", "Author");
        postJson("/books/" + fifthBook + "/loans", "{\"borrower\": \"Alice\"}").andExpect(status().isConflict());
    }

    @Test
    void borrow_limitIsPerBorrower() throws Exception {
        for (int i = 1; i <= 3; i++) {
            borrow(createBook("Book " + i, "Author"), "Alice");
        }
        borrow(createBook("Book 4", "Author"), "Bob");
    }

    @Test
    void borrow_limitIgnoresCaseOfNonAsciiNames() throws Exception {
        borrow(createBook("Book 1", "Author"), "Élodie Στέφανος");
        borrow(createBook("Book 2", "Author"), "élodie στέφανος");
        borrow(createBook("Book 3", "Author"), "ÉLODIE ΣΤΈΦΑΝΟΣ");
        long fourthBook = createBook("Book 4", "Author");

        postJson("/books/" + fourthBook + "/loans", "{\"borrower\": \"éLODIE Στέφανος\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void borrow_differentBooksConcurrently_respectsLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "Author");
            String borrower = i % 2 == 0 ? "Carol" : "CAROL";
            requests.add(() -> postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}")
                    .andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(requests);

        assertEquals(3, Collections.frequency(statuses, 201), statuses::toString);
        assertEquals(5, Collections.frequency(statuses, 409), statuses::toString);
        assertEquals(3, loans.count());
    }

    @Test
    void returnLoan_returnsLoanAndMakesBookAvailable() throws Exception {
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
    }

    @Test
    void returnLoan_alreadyReturned_returns409AndKeepsNewLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long firstLoan = borrow(bookId, "Alice");
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isConflict());
        expectAvailable(bookId, false);
    }

    @Test
    void returnLoan_unknown_returns404() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    // ---- Helpers

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title, String author) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"" + author + "\"}"));
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return idOf(postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}"));
    }

    private static long idOf(ResultActions result) throws Exception {
        String json = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(json, "$.id").longValue();
    }

    private static List<Integer> runConcurrently(List<Callable<Integer>> requests) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
            for (Future<Integer> future : executor.invokeAll(requests)) {
                statuses.add(future.get());
            }
        }
        return statuses;
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }

}
