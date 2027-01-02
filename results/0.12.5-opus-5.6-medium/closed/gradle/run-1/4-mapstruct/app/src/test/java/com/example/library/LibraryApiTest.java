package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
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
    void listsNoBooksWhenEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void createsBook() throws Exception {
        postJson("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}")
                .andExpect(status().isCreated())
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
            "{\"title\": \"  \", \"author\": \"A\"}",
            "{\"title\": \"T\", \"author\": \"\"}"
    })
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void missingValuePrevailsOverTooLongOne() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"\"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsBooks() throws Exception {
        long first = createBook("Dune");
        long second = createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].id").value(second))
                .andExpect(jsonPath("$[1].title").value("Emma"));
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

        borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));
        expectAvailable(bookId, false);
    }

    @Test
    void borrowingBookOnLoanConflicts() throws Exception {
        long bookId = createBook("Dune");
        borrow(bookId).andExpect(status().isCreated());

        borrow(bookId).andExpect(status().isConflict());
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void borrowingUnknownBookIsNotFound() throws Exception {
        borrow(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        expectAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId));

        returnLoan(loanId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));
        expectAvailable(bookId, true);

        borrow(bookId).andExpect(status().isCreated());
    }

    @Test
    void returningTwiceConflictsAndLeavesCurrentLoanAlone() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId));
        returnLoan(loanId).andExpect(status().isOk());
        borrow(bookId).andExpect(status().isCreated());

        returnLoan(loanId).andExpect(status().isConflict());
        expectAvailable(bookId, false);
    }

    @Test
    void returningUnknownLoanIsNotFound() throws Exception {
        returnLoan(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowsCreateOnlyOneLoan() throws Exception {
        long bookId = createBook("Dune");
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            requests.add(() -> borrow(bookId).andReturn().getResponse().getStatus());
        }

        assertThat(statusesOfConcurrent(requests)).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooksIgnoringCase() throws Exception {
        long firstLoan = idOf(borrow(createBook("A"), "Zoé"));
        borrow(createBook("B"), "ZOÉ").andExpect(status().isCreated());
        borrow(createBook("C"), "zoé").andExpect(status().isCreated());
        long fourth = createBook("D");

        borrow(fourth, "zOé").andExpect(status().isConflict());
        expectAvailable(fourth, true);
        borrow(createBook("E"), "Bob").andExpect(status().isCreated());

        returnLoan(firstLoan).andExpect(status().isOk());
        borrow(fourth, "Zoé").andExpect(status().isCreated());
        borrow(createBook("F"), "Zoé").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsCannotExceedLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i);
            requests.add(() -> borrow(bookId).andReturn().getResponse().getStatus());
        }

        assertThat(statusesOfConcurrent(requests)).containsOnly(201, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    private static List<Integer> statusesOfConcurrent(List<Callable<Integer>> requests) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(requests.size())) {
            for (Future<Integer> result : executor.invokeAll(requests)) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    @Test
    void responsesHoldExactlyTheDocumentedFields() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId));
        String book = "{\"id\": %d, \"title\": \"Dune\", \"author\": \"Someone\", \"available\": %s}";

        mvc.perform(get("/books/{id}", bookId))
                .andExpect(content().json(book.formatted(bookId, false), JsonCompareMode.STRICT));
        returnLoan(loanId).andExpect(content().json(
                "{\"id\": %d, \"bookId\": %d, \"borrower\": \"Alice\", \"returned\": true}".formatted(loanId, bookId),
                JsonCompareMode.STRICT));
        mvc.perform(get("/books"))
                .andExpect(content().json("[" + book.formatted(bookId, true) + "]", JsonCompareMode.STRICT));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"Someone\"}"));
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private ResultActions returnLoan(long loanId) throws Exception {
        return mvc.perform(post("/loans/{id}/return", loanId));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
