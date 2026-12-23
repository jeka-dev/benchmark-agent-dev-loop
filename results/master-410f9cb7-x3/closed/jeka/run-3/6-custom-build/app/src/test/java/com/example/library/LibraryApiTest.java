package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.example.library.loan.LoanService;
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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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
    private static final String TOO_LONG = "x".repeat(Book.MAX_TEXT_LENGTH + 1);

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
    void listIsEmptyWithoutBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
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
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}"
    })
    void rejectsBookWithMissingValue(String body) throws Exception {
        postJson("/books", body)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
        assertEquals(0, books.count());
    }

    @Test
    void missingValuePrevailsOverTooLongValue() throws Exception {
        postJson("/books", "{\"title\": \"" + TOO_LONG + "\", \"author\": \"\"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void otherInvalidBooksAreBadRequests() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
        postJson("/books", "{\"title\": \"" + TOO_LONG + "\", \"author\": \"Frank Herbert\"}")
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void listsBooks() throws Exception {
        long dune = createBook("Dune", "Frank Herbert");
        long emma = createBook("Emma", "Jane Austen");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].title").value("Emma"));
    }

    @Test
    void getsBook() throws Exception {
        long id = createBook("Dune", "Frank Herbert");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        borrow(bookId, "Alice")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));
        expectAvailable(bookId, false);
    }

    @Test
    void cannotBorrowBookOnLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice").andExpect(status().isCreated());

        borrow(bookId, "Bob").andExpect(status().isConflict());
        assertEquals(1, loans.count());
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}", "{\"borrower\": null}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        expectAvailable(bookId, true);
    }

    @Test
    void returnsBookWhichCanBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = idOf(borrow(bookId, "Alice"));

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));
        expectAvailable(bookId, true);

        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void cannotReturnLoanTwice() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = idOf(borrow(bookId, "Alice"));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrow(bookId, "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        // Bob's loan is unaffected
        expectAvailable(bookId, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void cannotBorrowMoreThanThreeBooksIgnoringCase() throws Exception {
        borrow(createBook("Book 1", "Author"), "Émile").andExpect(status().isCreated());
        borrow(createBook("Book 2", "Author"), "émile").andExpect(status().isCreated());
        borrow(createBook("Book 3", "Author"), "ÉMILE").andExpect(status().isCreated());
        long fourth = createBook("Book 4", "Author");

        borrow(fourth, "éMiLe").andExpect(status().isConflict());
        expectAvailable(fourth, true);
        assertEquals(3, loans.count());

        // Other borrowers are unaffected
        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returningBookMakesRoomForAnotherLoan() throws Exception {
        long firstLoan = idOf(borrow(createBook("Book 1", "Author"), "Alice"));
        borrow(createBook("Book 2", "Author"), "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 3", "Author"), "Alice").andExpect(status().isCreated());
        long fourth = createBook("Book 4", "Author");
        borrow(fourth, "Alice").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());

        borrow(fourth, "Alice").andExpect(status().isCreated());
        borrow(createBook("Book 5", "Author"), "Alice").andExpect(status().isConflict());
    }

    @Test
    void unknownBookIsNotFoundEvenForBorrowerAtTheLimit() throws Exception {
        for (int i = 0; i < 3; i++) {
            borrow(createBook("Book " + i, "Author"), "Alice").andExpect(status().isCreated());
        }
        borrow(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @Test
    void concurrentLoansOfDifferentBooksCannotExceedTheLimit() throws Exception {
        List<Callable<Boolean>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "Author");
            attempts.add(() -> tryToBorrow(bookId, "Alice"));
        }

        assertEquals(3, countSuccesses(attempts));
        assertEquals(3, loans.count());
    }

    @Test
    void onlyOneOfConcurrentBorrowersGetsTheBook() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        List<Callable<Boolean>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String borrower = "borrower-" + i;
            attempts.add(() -> tryToBorrow(bookId, borrower));
        }

        assertEquals(1, countSuccesses(attempts));
        assertEquals(1, loans.count());
    }

private boolean tryToBorrow(long bookId, String borrower) {
    try {
        loanService.borrow(bookId, borrower);
        return true;
    } catch (ConflictException e) {
        return false;
    }
}

private static int countSuccesses(List<Callable<Boolean>> attempts) throws Exception {
    int successes = 0;
    try (var executor = Executors.newFixedThreadPool(attempts.size())) {
        for (Future<Boolean> result : executor.invokeAll(attempts)) {
            if (result.get()) {
                successes++;
            }
        }
    }
    return successes;
}

private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private long createBook(String title, String author) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"" + author + "\"}")
                .andExpect(status().isCreated()));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private static long idOf(ResultActions response) throws Exception {
        Number id = JsonPath.read(response.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

}
