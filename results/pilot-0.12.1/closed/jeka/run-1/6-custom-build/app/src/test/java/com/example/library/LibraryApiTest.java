package com.example.library;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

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

import static org.hamcrest.Matchers.hasSize;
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
            "{\"author\": \"A\"}",
            "{\"title\": \"T\"}",
            "{\"title\": null, \"author\": \"A\"}",
            "{\"title\": \"\", \"author\": \"A\"}",
            "{\"title\": \"  \", \"author\": \"A\"}",
            "{\"title\": \"T\", \"author\": \"  \"}"
    })
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertEquals(0, books.count());
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void blankAuthorPrevailsOverTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void listsNoBookWhenLibraryIsEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listsBooks() throws Exception {
        long dune = createBook("Dune");
        long emma = createBook("Emma");
        borrow(emma, "Alice");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].available").value(false));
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
    void getUnknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune");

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
    void borrowBookOnLoanIsConflict() throws Exception {
        long bookId = createBook("Dune");
        borrow(bookId, "Alice");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}").andExpect(status().isConflict());

        assertEquals(1, loans.count());
    }

    @Test
    void borrowUnknownBookIsNotFound() throws Exception {
        postJson("/books/" + UNKNOWN_ID + "/loans", "{\"borrower\": \"Alice\"}").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    /** Several rounds, as a race does not show up every time. */
    @Test
    void lendsBookOnceToConcurrentBorrowers() throws Exception {
        int borrowers = 16;
        List<Integer> oneSuccess = new ArrayList<>(Collections.nCopies(borrowers, 409));
        oneSuccess.set(0, 201);

        for (int round = 1; round <= 30; round++) {
            long bookId = createBook("Dune");

            List<Integer> statuses = borrowConcurrently(Collections.nCopies(borrowers, bookId), i -> "Borrower " + i);

            assertEquals(oneSuccess, statuses, "round " + round);
            assertEquals(1, loans.count(), "round " + round);
            expectAvailable(bookId, false);
            emptyLibrary();
        }
    }

    @Test
    void borrowerCanHaveThreeBooksOnLoanAtMost() throws Exception {
        for (int i = 0; i < 3; i++) {
            borrow(createBook("Book " + i), "Alice");
        }
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}").andExpect(status().isConflict());

        expectAvailable(bookId, true);
        assertEquals(3, loans.count());
        borrow(bookId, "Bob");
    }

    @Test
    void loanLimitIgnoresCaseOfBorrower() throws Exception {
        borrow(createBook("A"), "Zoé");
        borrow(createBook("B"), "ZOÉ");
        borrow(createBook("C"), "zoé");
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"zOÉ\"}").andExpect(status().isConflict());
    }

    @Test
    void returningBookMakesRoomForAnotherLoan() throws Exception {
        long firstLoan = borrow(createBook("A"), "Alice");
        borrow(createBook("B"), "Alice");
        borrow(createBook("C"), "Alice");
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());

        borrow(createBook("D"), "Alice");

        postJson("/books/" + createBook("E") + "/loans", "{\"borrower\": \"Alice\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void loanLimitHoldsForConcurrentLoans() throws Exception {
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(createBook("Book " + i));
        }

        List<Integer> statuses = borrowConcurrently(bookIds, i -> "Alice");

        assertEquals(List.of(201, 201, 201, 409, 409, 409, 409, 409), statuses);
        assertEquals(3, loans.count());
    }

    @Test
    void returnsBook() throws Exception {
        long bookId = createBook("Dune");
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
    void returnLoanTwiceIsConflictAndKeepsNextLoan() throws Exception {
        long bookId = createBook("Dune");
        long firstLoan = borrow(bookId, "Alice");
        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void returnUnknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"Someone\"}"));
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return idOf(postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}"));
    }

    /** Borrows each book at the very same moment, the borrower being given by its index. Returns the sorted statuses. */
    private List<Integer> borrowConcurrently(List<Long> bookIds, IntFunction<String> borrower) throws Exception {
        CyclicBarrier start = new CyclicBarrier(bookIds.size());
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < bookIds.size(); i++) {
            String path = "/books/" + bookIds.get(i) + "/loans";
            String body = "{\"borrower\": \"" + borrower.apply(i) + "\"}";
            requests.add(() -> {
                start.await(10, TimeUnit.SECONDS);
                return postJson(path, body).andReturn().getResponse().getStatus();
            });
        }
        try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
            return executor.invokeAll(requests).stream().map(Future::resultNow).sorted().toList();
        }
    }

    private static long idOf(ResultActions created) throws Exception {
        String body = created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

}
