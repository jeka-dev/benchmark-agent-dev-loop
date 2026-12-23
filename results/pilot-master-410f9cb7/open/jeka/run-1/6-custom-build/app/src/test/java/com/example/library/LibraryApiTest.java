package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;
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
    void createsBook() throws Exception {
        String body = postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        long id = idOf(body);
        String expected = """
                {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}""".formatted(id);
        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().json(expected, JsonCompareMode.STRICT))
                .andExpect(content().json(body, JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "{\"title\": \"\", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"  \"}"})
    void rejectsBookWithMissingOrBlankValue(String json) throws Exception {
        postJson("/books", json).andExpect(status().is(422));

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "", "{\"title\": {}, \"author\": \"Frank Herbert\"}"})
    void rejectsUnreadableBook(String json) throws Exception {
        postJson("/books", json).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void blankValuePrevailsOverTooLongValue() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \"\"}".formatted("t".repeat(256)))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.detail").value("author must not be blank"));
    }

    @Test
    void acceptsTextUpToTheMaximumLength() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \"a\"}".formatted("t".repeat(255)))
                .andExpect(status().isCreated());
        postJson("/books", "{\"title\": \"%s\", \"author\": \"a\"}".formatted("t".repeat(256)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", JsonCompareMode.STRICT));

        long dune = createBook("Dune");
        long emma = createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].title").value("Emma"));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsThenReturnsBook() throws Exception {
        long book = createBook("Dune");

        String loanBody = borrow(book, "Alice")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long loan = idOf(loanBody);
        assertThat(loanBody).isEqualTo(
                "{\"id\":%d,\"bookId\":%d,\"borrower\":\"Alice\",\"returned\":false}".formatted(loan, book));
        expectAvailable(book, false);

        mvc.perform(post("/loans/{id}/return", loan))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "bookId": %d, "borrower": "Alice", "returned": true}""".formatted(loan, book),
                        JsonCompareMode.STRICT));
        expectAvailable(book, true);

        borrow(book, "Bob").andExpect(status().isCreated());
    }

    @Test
    void cannotBorrowBookOnLoan() throws Exception {
        long book = createBook("Dune");
        borrow(book, "Alice").andExpect(status().isCreated());

        borrow(book, "Bob").andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooks() throws Exception {
        long firstLoan = idOf(borrow(createBook("Book 1"), "Élodie").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        borrow(createBook("Book 2"), "élodie").andExpect(status().isCreated());
        borrow(createBook("Book 3"), "ÉLODIE").andExpect(status().isCreated());
        long book = createBook("Book 4");

        borrow(book, "éLoDiE").andExpect(status().isConflict());
        expectAvailable(book, true);

        // the limit is per borrower
        borrow(createBook("Book 5"), "Bob").andExpect(status().isCreated());

        // returning a book makes room for exactly one other
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(book, "Élodie").andExpect(status().isCreated());
        borrow(createBook("Book 6"), "Élodie").andExpect(status().isConflict());
    }

    @Test
    void borrowerAtTheLimitGetsNotFoundForUnknownBook() throws Exception {
        for (int i = 0; i < 3; i++) {
            borrow(createBook("Book " + i), "Alice").andExpect(status().isCreated());
        }

        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsLoanWithoutBorrower(String json) throws Exception {
        long book = createBook("Dune");

        postJson("/books/" + book + "/loans", json).andExpect(status().is(422));

        expectAvailable(book, true);
    }

    @Test
    void cannotReturnLoanTwice() throws Exception {
        long book = createBook("Dune");
        long firstLoan = idOf(borrow(book, "Alice").andReturn().getResponse().getContentAsString());
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(book, "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isConflict());

        // the loan of Bob is not affected
        expectAvailable(book, false);
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneOfConcurrentBorrowersGetsTheBook() throws Exception {
        long book = createBook("Dune");
        List<Callable<Integer>> borrowings = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String borrower = "Borrower " + i;
            borrowings.add(() -> borrow(book, borrower).andReturn().getResponse().getStatus());
        }

        expectConcurrentLoans(borrowings, 1);
    }

    @Test
    void concurrentLoansOfBorrowerDoNotExceedTheLimit() throws Exception {
        List<Callable<Integer>> borrowings = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long book = createBook("Book " + i);
            String borrower = i % 2 == 0 ? "Alice" : "ALICE";
            borrowings.add(() -> borrow(book, borrower).andReturn().getResponse().getStatus());
        }

        expectConcurrentLoans(borrowings, 3);
    }

    /** Runs all the borrowings at once, and expects some to succeed and the others to be in conflict. */
    private void expectConcurrentLoans(List<Callable<Integer>> borrowings, int expectedLoans) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(borrowings.size())) {
            List<Future<Integer>> results = new ArrayList<>();
            for (Callable<Integer> borrowing : borrowings) {
                results.add(executor.submit(() -> {
                    start.await();
                    return borrowing.call();
                }));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }

        List<Integer> expected = new ArrayList<>(Collections.nCopies(expectedLoans, 201));
        expected.addAll(Collections.nCopies(borrowings.size() - expectedLoans, 409));
        assertThat(statuses).containsExactlyInAnyOrderElementsOf(expected);
        assertThat(loans.count()).isEqualTo(expectedLoans);
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"%s\", \"author\": \"Someone\"}".formatted(title))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"%s\"}".formatted(borrower));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static long idOf(String json) {
        return JsonPath.<Number>read(json, "$.id").longValue();
    }

}
