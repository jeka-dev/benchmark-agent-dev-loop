package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.example.library.loan.LoanService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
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

    @Autowired
    private LoanService loanService;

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
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));

        assertThat(books.count()).isEqualTo(1);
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
    void missingOrBlankBookValueIsUnprocessable(String body) throws Exception {
        postJson("/books", body)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));

        assertThat(books.count()).isZero();
    }

    @Test
    void blankValueTakesPrecedenceOverTooLongOne() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \" \"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void malformedJsonIsBadRequest() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsNoBooksWhenEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", JsonCompareMode.STRICT));
    }

    @Test
    void listsAllBooks() throws Exception {
        long dune = givenBook("Dune", "Frank Herbert");
        long emma = givenBook("Emma", "Jane Austen");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true},
                         {"id": %d, "title": "Emma", "author": "Jane Austen", "available": true}]
                        """.formatted(dune, emma), JsonCompareMode.STRICT));
    }

    @Test
    void getsBook() throws Exception {
        long id = givenBook("Dune", "Frank Herbert");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}
                        """.formatted(id), JsonCompareMode.STRICT));
    }

    @Test
    void getUnknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));

        expectAvailable(bookId, false);
    }

    @Test
    void borrowingBookOnLoanIsConflict() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");
        loanService.borrowBook(bookId, "Alice");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}")
                .andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void borrowingUnknownBookIsNotFound() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", "{\"borrower\": \"Alice\"}")
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void missingOrBlankBorrowerIsUnprocessable(String body) throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");
        long loanId = loanService.borrowBook(bookId, "Alice").id();

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "bookId": %d, "borrower": "Alice", "returned": true}
                        """.formatted(loanId, bookId), JsonCompareMode.STRICT));
        expectAvailable(bookId, true);

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}")
                .andExpect(status().isCreated());
        expectAvailable(bookId, false);
    }

    @Test
    void returningOldLoanTwiceIsConflictAndKeepsCurrentLoan() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");
        long loanId = loanService.borrowBook(bookId, "Alice").id();
        loanService.returnLoan(loanId);
        loanService.borrowBook(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void returningUnknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfManyConcurrentBorrowersGetsTheBook() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");
        Callable<Integer> borrow = () -> postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}")
                .andReturn().getResponse().getStatus();

        List<Integer> statuses = runConcurrently(Collections.nCopies(8, borrow));

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void fourthSimultaneousLoanIsConflictIgnoringCase() throws Exception {
        givenLoans("Élodie", "élodie", "ÉLODIE");
        long bookId = givenBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"éLODIE\"}")
                .andExpect(status().isConflict());

        expectAvailable(bookId, true);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void loanLimitIsPerBorrower() throws Exception {
        givenLoans("Alice", "Alice", "Alice");
        long bookId = givenBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void returningBookMakesRoomForExactlyOneMore() throws Exception {
        long firstLoanId = givenLoans("Alice", "Alice", "Alice").getFirst();
        long dune = givenBook("Dune", "Frank Herbert");
        long emma = givenBook("Emma", "Jane Austen");

        mvc.perform(post("/loans/{id}/return", firstLoanId)).andExpect(status().isOk());

        postJson("/books/" + dune + "/loans", "{\"borrower\": \"alice\"}").andExpect(status().isCreated());
        postJson("/books/" + emma + "/loans", "{\"borrower\": \"alice\"}").andExpect(status().isConflict());
    }

    @Test
    void concurrentLoansCannotExceedTheLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = givenBook("Book " + i, "A");
            requests.add(() -> postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}")
                    .andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(requests);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(Collections.frequency(statuses, 201)).isEqualTo(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    private static List<Integer> runConcurrently(List<Callable<Integer>> requests) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
            for (Future<Integer> result : executor.invokeAll(requests)) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    /** Lends one new book to each of the given borrowers, and returns the loan ids. */
    private List<Long> givenLoans(String... borrowers) {
        List<Long> loanIds = new ArrayList<>();
        for (String borrower : borrowers) {
            loanIds.add(loanService.borrowBook(givenBook("Lent to " + borrower, "A"), borrower).id());
        }
        return loanIds;
    }

    private long givenBook(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }
}
