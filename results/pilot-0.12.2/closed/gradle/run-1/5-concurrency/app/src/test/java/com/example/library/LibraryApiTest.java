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
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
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

    // --- books ---

    @Test
    void createsBook() throws Exception {
        String body = postJson("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn().getResponse().getContentAsString();

        String expected = bookJson(idOf(body), "Dune", "Frank Herbert", true);
        mvc.perform(get("/books/{id}", idOf(body)))
                .andExpect(status().isOk())
                .andExpect(content().json(expected, JsonCompareMode.STRICT));
        assertThat(body).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"author\": \"A\"}",
            "{\"title\": \"T\"}",
            "{\"title\": \"  \", \"author\": \"A\"}",
            "{\"title\": \"T\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"A\"}",
            "{}"
    })
    void rejectsBookWithMissingOrBlankValue(String json) throws Exception {
        postJson("/books", json)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", ""})
    void rejectsUnreadableBook(String json) throws Exception {
        postJson("/books", json).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingValueTakesPrecedenceOverOtherInvalidValues() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"\"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void listsNoBooksWhenEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", JsonCompareMode.STRICT));
    }

    @Test
    void listsAllBooks() throws Exception {
        long first = givenBook("Dune", "Frank Herbert");
        long second = givenBook("Emma", "Jane Austen");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("["
                        + bookJson(first, "Dune", "Frank Herbert", true) + ","
                        + bookJson(second, "Emma", "Jane Austen", true) + "]", JsonCompareMode.STRICT));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    // --- loans ---

    @Test
    void borrowsBook() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");

        String body = borrow(bookId, "Alice")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).isEqualTo(loanJson(idOf(body), bookId, "Alice", false));
        expectAvailable(bookId, false);
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");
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
    void rejectsMissingOrBlankBorrower(String json) throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", json).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");
        long loanId = givenLoan(bookId, "Alice");

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(content().json(loanJson(loanId, bookId, "Alice", true), JsonCompareMode.STRICT));

        expectAvailable(bookId, true);
        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningTwiceConflictsAndLeavesCurrentLoanUntouched() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");
        long loanId = givenLoan(bookId, "Alice");
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        givenLoan(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooksOnLoan() throws Exception {
        for (int i = 1; i <= 3; i++) {
            givenLoan(givenBook("Book " + i, "Author"), "Alice");
        }
        long fourth = givenBook("Book 4", "Author");

        borrow(fourth, "Alice").andExpect(status().isConflict());

        expectAvailable(fourth, true);
        assertThat(loans.count()).isEqualTo(3);
        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void loanLimitIgnoresCaseOfBorrowerName() throws Exception {
        givenLoan(givenBook("Book 1", "Author"), "Zoé");
        givenLoan(givenBook("Book 2", "Author"), "ZOÉ");
        givenLoan(givenBook("Book 3", "Author"), "zoé");

        borrow(givenBook("Book 4", "Author"), "zOÉ").andExpect(status().isConflict());
    }

    @Test
    void returningABookMakesRoomForExactlyOneMoreLoan() throws Exception {
        long firstLoan = givenLoan(givenBook("Book 1", "Author"), "Alice");
        givenLoan(givenBook("Book 2", "Author"), "Alice");
        givenLoan(givenBook("Book 3", "Author"), "Alice");

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());

        borrow(givenBook("Book 4", "Author"), "Alice").andExpect(status().isCreated());
        borrow(givenBook("Book 5", "Author"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void onlyOneOfManyConcurrentBorrowersGetsTheBook() throws Exception {
        long bookId = givenBook("Dune", "Frank Herbert");

        List<Integer> statuses = borrowConcurrently(Collections.nCopies(8, bookId), "Someone");

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void concurrentLoansCannotExceedTheLimit() throws Exception {
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(givenBook("Book " + i, "Author"));
        }

        List<Integer> statuses = borrowConcurrently(bookIds, "Alice");

        assertThat(statuses).containsOnly(201, 409);
        assertThat(Collections.frequency(statuses, 201)).isEqualTo(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    // --- helpers ---

    /** Sends one borrow request per book id, all at the same time, and returns the response statuses. */
    private List<Integer> borrowConcurrently(List<Long> bookIds, String borrower) throws Exception {
        CyclicBarrier start = new CyclicBarrier(bookIds.size());
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(bookIds.size())) {
            List<Future<Integer>> results = new ArrayList<>();
            for (long bookId : bookIds) {
                results.add(executor.submit(() -> {
                    start.await();
                    return borrow(bookId, borrower).andReturn().getResponse().getStatus();
                }));
            }
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private long givenBook(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private long givenLoan(long bookId, String borrower) throws Exception {
        return idOf(borrow(bookId, borrower)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(available));
    }

    private static long idOf(String json) {
        return JsonPath.<Number>read(json, "$.id").longValue();
    }

    private static String bookJson(long id, String title, String author, boolean available) {
        return "{\"id\":%d,\"title\":\"%s\",\"author\":\"%s\",\"available\":%b}".formatted(id, title, author, available);
    }

    private static String loanJson(long id, long bookId, String borrower, boolean returned) {
        return "{\"id\":%d,\"bookId\":%d,\"borrower\":\"%s\",\"returned\":%b}".formatted(id, bookId, borrower, returned);
    }
}
