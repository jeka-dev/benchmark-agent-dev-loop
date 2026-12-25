package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
            "{\"title\": \"  \", \"author\": \"A\"}",
            "{\"title\": \"T\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"A\"}"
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
    void blankValuePrevailsOverTooLongValue() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.detail").value("author must not be blank"));
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(content().json("[]"));

        long first = givenBook("Dune");
        long second = givenBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].id").value(second));
    }

    @Test
    void getsBook() throws Exception {
        long id = givenBook("Dune");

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
        long id = givenBook("Dune");

        borrow(id)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(id))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));
        expectAvailable(id, false);
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        long id = givenBook("Dune");
        borrow(id).andExpect(status().isCreated());

        borrow(id).andExpect(status().isConflict());
        assertThat(loans.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \" \"}", "{\"borrower\": null}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long id = givenBook("Dune");

        postJson("/books/" + id + "/loans", body).andExpect(status().isUnprocessableContent());
        expectAvailable(id, true);
    }

    @Test
    void returnsBookWhichCanBeBorrowedAgain() throws Exception {
        long bookId = givenBook("Dune");
        borrow(bookId).andExpect(status().isCreated());
        long loanId = loans.findAll().getFirst().getId();

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));
        expectAvailable(bookId, true);

        borrow(bookId).andExpect(status().isCreated());

        // Returning the old loan again must not release the new one.
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        expectAvailable(bookId, false);
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowsCreateSingleLoan() throws Exception {
        long id = givenBook("Dune");
        Callable<Integer> attempt = () -> borrow(id).andReturn().getResponse().getStatus();

        List<Integer> statuses;
        try (var executor = Executors.newFixedThreadPool(8)) {
            statuses = executor.invokeAll(Collections.nCopies(8, attempt)).stream()
                    .map(Future::resultNow)
                    .toList();
        }

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void limitsBorrowerToThreeBooksIgnoringCase() throws Exception {
        borrow(givenBook("A"), "Zoë").andExpect(status().isCreated());
        borrow(givenBook("B"), "ZOË").andExpect(status().isCreated());
        borrow(givenBook("C"), "zoë").andExpect(status().isCreated());
        long fourth = givenBook("D");

        borrow(fourth, "zOë").andExpect(status().isConflict());
        expectAvailable(fourth, true);
        assertThat(loans.count()).isEqualTo(3);

        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningABookMakesRoomForAnotherOne() throws Exception {
        for (String title : List.of("A", "B", "C")) {
            borrow(givenBook(title)).andExpect(status().isCreated());
        }
        long fourth = givenBook("D");
        borrow(fourth).andExpect(status().isConflict());

        long loanId = loans.findAll().getFirst().getId();
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());

        borrow(fourth).andExpect(status().isCreated());
        borrow(givenBook("E")).andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsRespectTheLimit() throws Exception {
        List<Callable<Integer>> attempts = IntStream.range(0, 8)
                .mapToObj(i -> givenBook("Book " + i))
                .<Callable<Integer>>map(id -> () -> borrow(id).andReturn().getResponse().getStatus())
                .toList();

        List<Integer> statuses;
        try (var executor = Executors.newFixedThreadPool(8)) {
            statuses = executor.invokeAll(attempts).stream().map(Future::resultNow).toList();
        }

        assertThat(statuses).containsExactlyInAnyOrder(201, 201, 201, 409, 409, 409, 409, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    private long givenBook(String title) {
        return books.save(new Book(title, "Some Author")).getId();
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

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
