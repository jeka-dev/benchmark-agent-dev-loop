package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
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
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void acceptsVeryLongTitle() throws Exception {
        String title = "x".repeat(5_000);
        long id = createBook(title);

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(title));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"title\": \"Dune\"}",
        "{\"author\": \"Frank Herbert\"}",
        "{\"title\": null, \"author\": \"Frank Herbert\"}",
        "{\"title\": \"\", \"author\": \"Frank Herbert\"}",
        "{\"title\": \"Dune\", \"author\": \"   \"}"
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
    void listsNoBooksWhenLibraryIsEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listsAllBooks() throws Exception {
        createBook("Dune");
        createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", contains("Dune", "Emma")));
    }

    @Test
    void getsBookById() throws Exception {
        long id = createBook("Dune");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void returns404ForUnknownBook() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune");

        borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));
        expectAvailable(bookId, false);
    }

    @Test
    void refusesToBorrowBookAlreadyOnLoan() throws Exception {
        long bookId = createBook("Dune");
        borrow(bookId).andExpect(status().isCreated());

        borrow(bookId).andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void refusesToBorrowUnknownBook() throws Exception {
        borrow(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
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
    void refusesToReturnLoanTwiceEvenIfBookIsBorrowedAgain() throws Exception {
        long bookId = createBook("Dune");
        long loanId = idOf(borrow(bookId));
        returnLoan(loanId).andExpect(status().isOk());
        borrow(bookId).andExpect(status().isCreated());

        returnLoan(loanId).andExpect(status().isConflict());

        expectAvailable(bookId, false);
    }

    @Test
    void returns404ForUnknownLoan() throws Exception {
        returnLoan(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void refusesFourthSimultaneousLoanUntilABookIsReturned() throws Exception {
        long firstLoan = idOf(borrow(createBook("Book 1"), "Alice"));
        borrow(createBook("Book 2"), "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 3"), "Alice").andExpect(status().isCreated());
        long fourthBook = createBook("Book 4");

        borrow(fourthBook, "Alice").andExpect(status().isConflict());
        expectAvailable(fourthBook, true);

        returnLoan(firstLoan).andExpect(status().isOk());
        borrow(fourthBook, "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 5"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void comparesBorrowersIgnoringCase() throws Exception {
        borrow(createBook("Book 1"), "Éloïse").andExpect(status().isCreated());
        borrow(createBook("Book 2"), "éloïse").andExpect(status().isCreated());
        borrow(createBook("Book 3"), "ÉLOÏSE").andExpect(status().isCreated())
                .andExpect(jsonPath("$.borrower").value("ÉLOÏSE"));

        borrow(createBook("Book 4"), "éLOïSE").andExpect(status().isConflict());
    }

    @Test
    void limitsEachBorrowerSeparately() throws Exception {
        for (int i = 1; i <= 3; i++) {
            borrow(createBook("Book " + i), "Alice").andExpect(status().isCreated());
        }

        borrow(createBook("Book 4"), "Bob").andExpect(status().isCreated());
    }

    @Test
    void concurrentLoansCannotExceedTheLimit() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            long bookId = createBook("Book " + i);
            attempts.add(() -> borrow(bookId, "Alice").andReturn().getResponse().getStatus());
        }

        assertThat(statusesOfConcurrent(attempts))
                .containsOnly(201, 409)
                .filteredOn(status -> status == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void onlyOneConcurrentBorrowerGetsTheBook() throws Exception {
        long bookId = createBook("Dune");
        Callable<Integer> attempt = () -> borrow(bookId).andReturn().getResponse().getStatus();

        assertThat(statusesOfConcurrent(Collections.nCopies(8, attempt)))
                .containsOnlyOnce(201)
                .containsOnly(201, 409);
        assertThat(loans.count()).isEqualTo(1);
    }

    private static List<Integer> statusesOfConcurrent(List<Callable<Integer>> attempts) throws Exception {
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(attempts.size())) {
            for (Future<Integer> result : executor.invokeAll(attempts)) {
                statuses.add(result.get());
            }
        }
        return statuses;
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createBook(String title) throws Exception {
        return idOf(postJson("/books", """
                {"title": "%s", "author": "Some Author"}""".formatted(title)));
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower));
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
