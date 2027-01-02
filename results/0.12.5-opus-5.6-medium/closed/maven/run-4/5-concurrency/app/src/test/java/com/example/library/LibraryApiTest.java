package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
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

    @Test
    void createsBook() throws Exception {
        postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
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
            "{\"title\": null, \"author\": \"A\"}",
            "{}"})
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTitleLongerThanColumn() throws Exception {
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
                .andExpect(jsonPath("$.length()").value(2))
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
        borrow(UNKNOWN_ID).andExpect(status().isNotFound());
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
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune");
        borrow(bookId).andExpect(status().isCreated());
        borrow(bookId).andExpect(status().isConflict());
        assertThat(loans.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \" \"}", "{\"borrower\": null}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune");
        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        expectAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId));

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));
        expectAvailable(bookId, true);

        borrow(bookId).andExpect(status().isCreated());

        // Returning the old loan again must not free the book from its new loan.
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        expectAvailable(bookId, false);
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsBorrowAndReturnOnlyOnce() throws Exception {
        long bookId = createBook("Dune");

        assertThat(statusesOfConcurrent(() -> borrow(bookId)))
                .containsOnly(201, 409).containsOnlyOnce(201);

        long loanId = loans.findAll().getFirst().getId();
        assertThat(statusesOfConcurrent(() -> mvc.perform(post("/loans/{id}/return", loanId))))
                .containsOnly(200, 409).containsOnlyOnce(200);
        expectAvailable(bookId, true);
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooks() throws Exception {
        long firstLoan = idOf(borrow(createBook("One"), "Alice").andExpect(status().isCreated()));
        borrow(createBook("Two"), "ALICE").andExpect(status().isCreated());
        borrow(createBook("Three"), "alice").andExpect(status().isCreated());

        long fourth = createBook("Four");
        borrow(fourth, "aLiCe").andExpect(status().isConflict());
        expectAvailable(fourth, true);
        borrow(createBook("Five"), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourth, "Alice").andExpect(status().isCreated());
        borrow(createBook("Six"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void concurrentLoansCannotExceedLimit() throws Exception {
        Queue<Long> bookIds = new ConcurrentLinkedQueue<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(createBook("Book " + i));
        }

        assertThat(statusesOfConcurrent(() -> borrow(bookIds.remove())))
                .containsOnly(201, 409)
                .filteredOn(status -> status == 201).hasSize(3);
    }

    @Test
    void responsesHoldExactlyTheDocumentedFields() throws Exception {
        long bookId = createBook("Dune");
        mvc.perform(get("/books/{id}", bookId)).andExpect(content().json("""
                {"id": %d, "title": "Dune", "author": "Someone", "available": true}""".formatted(bookId),
                JsonCompareMode.STRICT));

        ResultActions loan = borrow(bookId);
        loan.andExpect(content().json("""
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": false}""".formatted(idOf(loan), bookId),
                JsonCompareMode.STRICT));
    }

    private List<Integer> statusesOfConcurrent(Callable<ResultActions> request) throws Exception {
        Callable<Integer> call = () -> request.call().andReturn().getResponse().getStatus();
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> future : executor.invokeAll(Collections.nCopies(8, call))) {
                statuses.add(future.get());
            }
        }
        return statuses;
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
