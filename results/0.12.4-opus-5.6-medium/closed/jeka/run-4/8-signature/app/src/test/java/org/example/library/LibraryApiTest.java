package org.example.library;

import com.jayway.jsonpath.JsonPath;
import org.example.library.book.BookRepository;
import org.example.library.loan.LoanRepository;
import org.example.library.loan.LoanService;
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
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiTest {

    private static final long UNKNOWN_ID = 999_999;

    @Autowired
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Autowired
    LoanService loanService;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void createsBook() throws Exception {
        postJson("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \" \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}"
    })
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));

        createBook("Dune");
        createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", contains("Dune", "Emma")));
    }

    @Test
    void getsBook() throws Exception {
        long id = createBook("Dune");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"));
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsThenReturnsThenBorrowsAgain() throws Exception {
        long bookId = createBook("Dune");

        ResultActions borrowed = borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));
        long loanId = idOf(borrowed);
        expectAvailable(bookId, false);
        borrow(bookId).andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));
        expectAvailable(bookId, true);

        // Returning the old loan again must not release the book from its new loan
        borrow(bookId).andExpect(status().isCreated());
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        expectAvailable(bookId, false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"  \"}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        expectAvailable(bookId, true);
    }

    @Test
    void unknownBookOrLoanIsNotFound() throws Exception {
        borrow(UNKNOWN_ID).andExpect(status().isNotFound());
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void missingValuePrevailsOverTooLongValue() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"\"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void limitsLoansPerBorrowerIgnoringCase() throws Exception {
        long firstLoanId = idOf(borrow(createBook("Book 1"), "Alice").andExpect(status().isCreated()));
        borrow(createBook("Book 2"), "ALICE").andExpect(status().isCreated());
        borrow(createBook("Book 3"), "alice").andExpect(status().isCreated());

        long bookId = createBook("Book 4");
        borrow(bookId, "aLiCe").andExpect(status().isConflict());
        expectAvailable(bookId, true);

        // Other borrowers are not affected
        borrow(createBook("Book 5"), "Bob").andExpect(status().isCreated());

        // Returning a book makes room for exactly one other
        mvc.perform(post("/loans/{id}/return", firstLoanId)).andExpect(status().isOk());
        borrow(bookId, "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 6"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsOfDifferentBooksRespectTheLimit() throws Exception {
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(createBook("Book " + i));
        }

        assertEquals(3, borrowConcurrently(bookIds));
        assertEquals(3, loans.count());
    }

    @Test
    void concurrentBorrowsCreateOnlyOneLoan() throws Exception {
        long bookId = createBook("Dune");

        assertEquals(1, borrowConcurrently(Collections.nCopies(8, bookId)));
        assertEquals(1, loans.count());
    }

    /** Borrows all the books at once for the same borrower, and returns the number of successes. */
    private int borrowConcurrently(List<Long> bookIds) throws Exception {
        List<Callable<Boolean>> attempts = new ArrayList<>();
        for (long bookId : bookIds) {
            attempts.add(() -> {
                try {
                    loanService.borrow(bookId, "Alice");
                    return true;
                } catch (ConflictException e) {
                    return false;
                }
            });
        }
        int successes = 0;
        try (var executor = Executors.newFixedThreadPool(attempts.size())) {
            for (Future<Boolean> attempt : executor.invokeAll(attempts)) {
                successes += attempt.get() ? 1 : 0;
            }
        }
        return successes;
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"Someone\"}")
                .andExpect(status().isCreated()));
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
