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

    private static final String DUNE = """
            {"title": "Dune", "author": "Frank Herbert"}""";
    private static final String ALICE = """
            {"borrower": "Alice"}""";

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
                .andExpect(content().json("[]", JsonCompareMode.STRICT));
    }

    @Test
    void createsThenReadsBook() throws Exception {
        String body = postJson("/books", DUNE)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = idOf(body);
        String expected = """
                {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}""".formatted(id);

        assertThat(books.count()).isOne();
        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().json(expected, JsonCompareMode.STRICT))
                .andExpect(content().json(body, JsonCompareMode.STRICT));
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[" + expected + "]", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"title\": \"Dune\"}",
        "{\"author\": \"Frank Herbert\"}",
        "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
        "{\"title\": \"Dune\", \"author\": \"\"}",
        "{\"title\": null, \"author\": \"Frank Herbert\"}"
    })
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void blankValuePrevailsOverTooLongOne() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \" \"}".formatted("x".repeat(256)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"%s\", \"author\": \"A\"}".formatted("x".repeat(256)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", ALICE).andExpect(status().isNotFound());
    }

    @Test
    void borrowsReturnsAndBorrowsAgain() throws Exception {
        long bookId = createBook();

        String body = postJson("/books/" + bookId + "/loans", ALICE)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long loanId = idOf(body);
        assertThat(loans.existsById(loanId)).isTrue();
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id": %d, "bookId": %d, "borrower": "Alice", "returned": true}"""
                        .formatted(loanId, bookId), JsonCompareMode.STRICT));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Bob"))
                .andExpect(jsonPath("$.returned").value(false));

        // Returning the old loan again must not free the book Bob now holds.
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = createBook();
        postJson("/books/" + bookId + "/loans", ALICE).andExpect(status().isCreated());

        postJson("/books/" + bookId + "/loans", ALICE).andExpect(status().isConflict());
        assertThat(loans.count()).isOne();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \" \"}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsBorrowAndReturnOnlyOnce() throws Exception {
        long bookId = createBook();
        assertThat(inParallel(8, () -> postJson("/books/" + bookId + "/loans", ALICE)
                .andReturn().getResponse().getStatus()))
                .containsExactlyInAnyOrder(201, 409, 409, 409, 409, 409, 409, 409);

        long loanId = loans.findAll().getFirst().getId();
        assertThat(inParallel(8, () -> mvc.perform(post("/loans/{id}/return", loanId))
                .andReturn().getResponse().getStatus()))
                .containsExactlyInAnyOrder(200, 409, 409, 409, 409, 409, 409, 409);
    }

    @Test
    void borrowerCannotHaveMoreThanThreeBooks() throws Exception {
        long firstLoan = idOf(borrow(createBook(), "Zoé").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        borrow(createBook(), "ZOÉ").andExpect(status().isCreated());
        borrow(createBook(), "zoé").andExpect(status().isCreated());

        long fourth = createBook();
        borrow(fourth, "zOé").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(createBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourth, "Zoé").andExpect(status().isCreated());
        borrow(createBook(), "Zoé").andExpect(status().isConflict());
    }

    @Test
    void concurrentLoansOfDifferentBooksRespectLimit() throws Exception {
        assertThat(inParallel(8, () -> borrow(createBook(), "Alice").andReturn().getResponse().getStatus()))
                .containsExactlyInAnyOrder(201, 201, 201, 409, 409, 409, 409, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    private static List<Integer> inParallel(int count, Callable<Integer> request) throws Exception {
        try (var executor = Executors.newFixedThreadPool(count)) {
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : executor.invokeAll(Collections.nCopies(count, request))) {
                statuses.add(result.get());
            }
            return statuses;
        }
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private long createBook() throws Exception {
        return idOf(postJson("/books", DUNE).andReturn().getResponse().getContentAsString());
    }

    private static long idOf(String json) {
        return JsonPath.<Number>read(json, "$.id").longValue();
    }
}
