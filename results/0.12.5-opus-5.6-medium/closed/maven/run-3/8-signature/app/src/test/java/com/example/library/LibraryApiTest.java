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
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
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
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"author\": \"A\"}",
            "{\"title\": \"T\"}",
            "{\"title\": \"  \", \"author\": \"A\"}",
            "{\"title\": \"T\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"A\"}"
    })
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void listsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(content().json("[]"));

        createBook("Dune");
        createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].title").value("Emma"));
    }

    @Test
    void getsBook() throws Exception {
        long id = createBook("Dune");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
        postJson("/books/" + UNKNOWN_ID + "/loans", "{\"borrower\": \"Alice\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune");

        borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));
        expectAvailable(bookId, false);

        borrow(bookId).andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \" \"}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        expectAvailable(bookId, true);
    }

    @Test
    void returnsBook() throws Exception {
        long bookId = createBook("Dune");
        borrow(bookId);
        long loanId = loans.findAll().getFirst().getId();

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));
        expectAvailable(bookId, true);

        // Returning the old loan again must not release the book's new loan
        borrow(bookId).andExpect(status().isCreated());
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        expectAvailable(bookId, false);
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void otherInvalidRequestsAreStillBadRequests() throws Exception {
        String tooLong = "x".repeat(256);
        postJson("/books", "not json").andExpect(status().isBadRequest());
        postJson("/books", "{\"title\": \"" + tooLong + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
        // A blank value takes precedence over another invalid one
        postJson("/books", "{\"title\": \"" + tooLong + "\", \"author\": \" \"}")
                .andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void limitsBorrowerToThreeBooksAtATime() throws Exception {
        borrow(createBook("One"), "Alice").andExpect(status().isCreated());
        borrow(createBook("Two"), "ALICE").andExpect(status().isCreated());
        borrow(createBook("Three"), "alice").andExpect(status().isCreated());

        long fourth = createBook("Four");
        borrow(fourth, "aLiCe").andExpect(status().isConflict());
        expectAvailable(fourth, true);
        borrow(createBook("Five"), "Bob").andExpect(status().isCreated());

        long loanId = loans.findAll().getFirst().getId();
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());

        borrow(fourth, "Alice").andExpect(status().isCreated());
        borrow(createBook("Six"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsCannotExceedLimit() throws Exception {
        List<Callable<Boolean>> attempts = IntStream.range(0, 8)
                .mapToObj(i -> {
                    long bookId = createBook("Book " + i);
                    return (Callable<Boolean>) () -> tryBorrow(bookId, i % 2 == 0 ? "Alice" : "ALICE");
                })
                .toList();

        assertThat(runConcurrently(attempts)).filteredOn(borrowed -> borrowed).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void concurrentBorrowsCreateOnlyOneLoan() throws Exception {
        long bookId = createBook("Dune");
        Callable<Boolean> attempt = () -> tryBorrow(bookId, "Alice");

        assertThat(runConcurrently(Collections.nCopies(8, attempt))).containsOnlyOnce(true);
        assertThat(loans.count()).isEqualTo(1);
    }

    private boolean tryBorrow(long bookId, String borrower) {
        try {
            loanService.borrowBook(bookId, borrower);
            return true;
        } catch (ConflictException e) {
            return false;
        }
    }

    private static List<Boolean> runConcurrently(List<Callable<Boolean>> attempts) throws Exception {
        List<Boolean> results = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(attempts.size())) {
            for (Future<Boolean> result : executor.invokeAll(attempts)) {
                results.add(result.get());
            }
        }
        return results;
    }

    private long createBook(String title) {
        return books.save(new Book(title, "Some Author")).getId();
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }
}
