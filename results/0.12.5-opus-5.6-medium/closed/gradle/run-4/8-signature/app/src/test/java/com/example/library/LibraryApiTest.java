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
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \" \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}"
    })
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(content().json("[]"));

        long first = createBook("Dune");
        long second = createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].id").value(second));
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
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune");

        borrow(bookId, "Alice")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));
        assertAvailable(bookId, false);
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune");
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
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        assertAvailable(bookId, true);
    }

    @Test
    void returnsLoanAndBookCanBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId, "Alice"));

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));
        assertAvailable(bookId, true);

        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningOldLoanAgainDoesNotReleaseBook() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId, "Alice"));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrow(bookId, "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        assertAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void onlyOneConcurrentBorrowSucceeds() throws Exception {
        long bookId = createBook("Dune");
        Callable<Integer> attempt = () -> borrow(bookId, "Alice").andReturn().getResponse().getStatus();

        assertThat(runConcurrently(Collections.nCopies(8, attempt)))
                .containsOnly(201, 409)
                .containsOnlyOnce(201);
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooksIgnoringCase() throws Exception {
        long firstLoan = idOf(borrow(createBook("A"), "Alice"));
        borrow(createBook("B"), "ALICE").andExpect(status().isCreated());
        borrow(createBook("C"), "alice").andExpect(status().isCreated());
        long fourth = createBook("D");

        borrow(fourth, "aLiCe").andExpect(status().isConflict());
        assertAvailable(fourth, true);
        borrow(createBook("E"), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourth, "Alice").andExpect(status().isCreated());
        borrow(createBook("F"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsCannotExceedLimit() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i);
            String borrower = i % 2 == 0 ? "Alice" : "ALICE";
            attempts.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = runConcurrently(attempts);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(Collections.frequency(statuses, 201)).isEqualTo(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    private static List<Integer> runConcurrently(List<Callable<Integer>> attempts) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(attempts.size())) {
            for (Future<Integer> result : executor.invokeAll(attempts)) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"Someone\"}"));
    }

    private long idOf(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    private void assertAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }
}
