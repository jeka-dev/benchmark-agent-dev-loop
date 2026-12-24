package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.example.library.loan.LoanService;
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
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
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

    @Autowired
    private LoanService loanService;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void createBook_returnsCreatedBook() throws Exception {
        postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        assertEquals(1, books.count());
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
    void createBook_missingValue_returns422(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @Test
    void createBook_malformedJson_returns400() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void createBook_blankTitleAndTooLongAuthor_returns422() throws Exception {
        postJson("/books", "{\"title\": \"\", \"author\": \"" + "x".repeat(256) + "\"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void createBook_tooLongTitle_returns400() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"a\"}")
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
        long dune = givenBook("Dune", "Frank Herbert");
        long emma = givenBook("Emma", "Jane Austen");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].author").value("Jane Austen"));
    }

    @Test
    void getBook_returnsBook() throws Exception {
        long id = givenBook("Dune", "Frank Herbert");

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

    @Test
    void borrowBook_returnsLoanAndMakesBookUnavailable() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");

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
    void borrowBook_alreadyOnLoan_returns409() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");
        loanService.borrowBook(bookId, "Alice");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}")
                .andExpect(status().isConflict());
        assertEquals(1, loans.count());
    }

    @Test
    void borrowBook_unknownBook_returns404() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", "{\"borrower\": \"Alice\"}")
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void borrowBook_missingBorrower_returns422(String body) throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        expectAvailable(bookId, true);
    }

    @Test
    void borrowBook_sameBookConcurrently_succeedsOnlyOnce() throws Exception {
        for (int round = 1; round <= 50; round++) {
            long bookId = givenBook("Dune", "Frank Herbert");
            List<Callable<Integer>> requests = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                // different borrowers, so that the 409 cannot come from the limit per borrower
                String body = "{\"borrower\": \"Reader " + round + "-" + i + "\"}";
                requests.add(() -> postJson("/books/" + bookId + "/loans", body).andReturn().getResponse().getStatus());
            }

            assertEquals(List.of(201, 409, 409, 409, 409, 409, 409, 409), sendAtSameTime(requests), "round " + round);
            assertEquals(round, loans.count());
        }
    }

    @Test
    void borrowBook_moreThanThreeOnLoan_returns409() throws Exception {
        borrowThreeBooks("Alice", "ALICE", "alice");
        long bookId = givenBook("Emma", "Jane Austen");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"aLiCe\"}")
                .andExpect(status().isConflict());
        assertEquals(3, loans.count());
        expectAvailable(bookId, true);
    }

    @Test
    void borrowBook_limitIsPerBorrower() throws Exception {
        borrowThreeBooks("Alice", "Alice", "Alice");
        long bookId = givenBook("Emma", "Jane Austen");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void borrowBook_afterReturningOne_succeedsOnce() throws Exception {
        long loanId = borrowThreeBooks("Alice", "Alice", "Alice");
        long emma = givenBook("Emma", "Jane Austen");
        long dracula = givenBook("Dracula", "Bram Stoker");
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());

        postJson("/books/" + emma + "/loans", "{\"borrower\": \"alice\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.borrower").value("alice"));
        postJson("/books/" + dracula + "/loans", "{\"borrower\": \"Alice\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void borrowBook_differentBooksConcurrently_neverExceedsLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = givenBook("Book " + i, "Author");
            String borrower = i % 2 == 0 ? "Alice" : "alice";
            requests.add(() -> postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}")
                    .andReturn().getResponse().getStatus());
        }

        assertEquals(List.of(201, 201, 201, 409, 409, 409, 409, 409), sendAtSameTime(requests));
        assertEquals(3, loans.count());
    }

    @Test
    void returnLoan_makesBookAvailableAgain() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");
        long loanId = loanService.borrowBook(bookId, "Alice").id();

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));
        expectAvailable(bookId, true);

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void returnLoan_alreadyReturned_returns409AndKeepsCurrentLoan() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");
        long loanId = loanService.borrowBook(bookId, "Alice").id();
        loanService.returnLoan(loanId);
        loanService.borrowBook(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        expectAvailable(bookId, false);
    }

    @Test
    void returnLoan_unknown_returns404() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    private long givenBook(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    /** Borrows one new book per given name, and returns the id of the last loan. */
    private long borrowThreeBooks(String first, String second, String third) {
        loanService.borrowBook(givenBook("Book 1", "Author"), first);
        loanService.borrowBook(givenBook("Book 2", "Author"), second);
        return loanService.borrowBook(givenBook("Book 3", "Author"), third).id();
    }

    /** Releases all the requests together, once every thread is ready, and returns the sorted statuses. */
    private static List<Integer> sendAtSameTime(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(requests.size())) {
            List<Future<Integer>> results = new ArrayList<>();
            for (Callable<Integer> request : requests) {
                results.add(executor.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }
        statuses.sort(null);
        return statuses;
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }
}
