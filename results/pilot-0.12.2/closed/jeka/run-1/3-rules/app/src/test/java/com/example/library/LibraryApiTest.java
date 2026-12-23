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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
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
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": \"Dune\", \"author\": null}",
            "{}"})
    void createBook_missingOrBlankValue_returns422(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void createBook_malformedJson_returns400() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void createBook_blankTitleAndTooLongAuthor_returns422() throws Exception {
        postJson("/books", "{\"title\": \"\", \"author\": \"" + "x".repeat(256) + "\"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void createBook_tooLongTitle_returns400() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"Someone\"}")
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

    @Test
    void borrowBook_returnsLoanAndMakesBookUnavailable() throws Exception {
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
    void borrowBook_alreadyOnLoan_returns409() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice").andExpect(status().isCreated());

        borrow(bookId, "Bob").andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void borrowBook_unknownBook_returns404() throws Exception {
        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}", "{\"borrower\": null}"})
    void borrowBook_missingOrBlankBorrower_returns422(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void borrowBook_fourthLoanOfBorrower_returns409() throws Exception {
        borrow(createBook("Book 1", "Someone"), "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 2", "Someone"), "ALICE").andExpect(status().isCreated());
        borrow(createBook("Book 3", "Someone"), "alice").andExpect(status().isCreated());
        long fourth = createBook("Book 4", "Someone");

        borrow(fourth, "aLiCe").andExpect(status().isConflict());

        expectAvailable(fourth, true);
        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void borrowBook_afterReturningOne_isAllowedAgain() throws Exception {
        long firstLoan = loanService.borrow(createBook("Book 1", "Someone"), "Alice").id();
        loanService.borrow(createBook("Book 2", "Someone"), "Alice");
        loanService.borrow(createBook("Book 3", "Someone"), "Alice");
        long fourth = createBook("Book 4", "Someone");
        borrow(fourth, "Alice").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());

        borrow(fourth, "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 5", "Someone"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void borrowBook_sameBorrowerConcurrently_neverExceedsLimit() throws Exception {
        List<Callable<Object>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "Someone");
            String borrower = i % 2 == 0 ? "Alice" : "alice";
            attempts.add(() -> loanService.borrow(bookId, borrower));
        }

        assertThat(countSuccesses(attempts)).isEqualTo(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void borrowBook_concurrently_succeedsOnlyOnce() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        List<Callable<Object>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String borrower = "Borrower " + i;
            attempts.add(() -> loanService.borrow(bookId, borrower));
        }

        assertThat(countSuccesses(attempts)).isEqualTo(1);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void returnLoan_makesBookAvailableAndBorrowableAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = loanService.borrow(bookId, "Alice").id();

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        expectAvailable(bookId, true);
        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returnLoan_alreadyReturned_returns409AndKeepsCurrentLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = loanService.borrow(bookId, "Alice").id();
        loanService.giveBack(loanId);
        loanService.borrow(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void returnLoan_unknown_returns404() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    /** Runs the attempts at the same time. Those that fail must do so because of a conflict. */
    private static int countSuccesses(List<Callable<Object>> attempts) throws InterruptedException {
        int successes = 0;
        try (var executor = Executors.newFixedThreadPool(attempts.size())) {
            for (Future<Object> attempt : executor.invokeAll(attempts)) {
                try {
                    attempt.get();
                    successes++;
                } catch (ExecutionException e) {
                    assertThat(e).hasCauseInstanceOf(ConflictException.class);
                }
            }
        }
        return successes;
    }

    private long createBook(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private ResultActions postJson(String uri, String body) throws Exception {
        return mvc.perform(post(uri).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }

}
