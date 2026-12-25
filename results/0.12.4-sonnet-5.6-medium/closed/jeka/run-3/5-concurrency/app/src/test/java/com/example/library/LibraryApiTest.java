package com.example.library;

import com.jayway.jsonpath.JsonPath;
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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void libraryWithoutBooksListsNothing() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void createsListsAndGetsBooks() throws Exception {
        int id = id(postJson("/books", "{\"title\": \"Dune\", \"author\": \"Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Herbert"))
                .andExpect(jsonPath("$.available").value(true)));

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Herbert\"}",
            "{\"title\": \" \", \"author\": \"Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}"
    })
    void rejectsMissingOrBlankBookValues(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @Test
    void rejectsMalformedOrOverlongRequestsAsBadRequests() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
        String tooLong = "x".repeat(256);
        postJson("/books", "{\"title\": \"" + tooLong + "\", \"author\": \"A\"}").andExpect(status().isBadRequest());
        postJson("/books/" + newBook() + "/loans", "{\"borrower\": \"" + tooLong + "\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void limitsABorrowerToThreeBooksIgnoringCase() throws Exception {
        int firstLoan = id(borrow(newBook(), "Ann").andExpect(status().isCreated()));
        borrow(newBook(), "ANN").andExpect(status().isCreated());
        borrow(newBook(), "ann").andExpect(status().isCreated());
        int fourth = newBook();

        borrow(fourth, "aNn").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        // Other borrowers are not affected
        borrow(newBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourth, "Ann").andExpect(status().isCreated());
        borrow(newBook(), "Ann").andExpect(status().isConflict());
    }

    @Test
    void keepsTheLoanLimitUnderConcurrentRequests() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            int bookId = newBook();
            requests.add(() -> borrow(bookId, "Ann").andReturn().getResponse().getStatus());
        }

        try (var executor = Executors.newFixedThreadPool(12)) {
            List<Integer> statuses = executor.invokeAll(requests)
                    .stream().map(future -> future.resultNow()).toList();

            assertEquals(3, statuses.stream().filter(s -> s == 201).count(), statuses.toString());
            assertEquals(9, statuses.stream().filter(s -> s == 409).count(), statuses.toString());
        }
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\": \"Ann\"}").andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsInvalidBorrower(String body) throws Exception {
        postJson("/books/" + newBook() + "/loans", body).andExpect(status().isUnprocessableContent());
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        int bookId = newBook();
        int loanId = id(postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Ann\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false)));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}").andExpect(status().isCreated());
    }

@Test
void exposesExactlyTheFieldsOfTheContract() throws Exception {
    int bookId = newBook();
    String book = "{\"id\": " + bookId + ", \"title\": \"Emma\", \"author\": \"Austen\", \"available\": true}";
    mvc.perform(get("/books/{id}", bookId)).andExpect(content().json(book, JsonCompareMode.STRICT));
    mvc.perform(get("/books")).andExpect(content().json("[" + book + "]", JsonCompareMode.STRICT));

    var borrowed = borrow(bookId, "Ann");
    int loanId = id(borrowed);
    String loan = "{\"id\": " + loanId + ", \"bookId\": " + bookId + ", \"borrower\": \"Ann\", \"returned\": ";
    borrowed.andExpect(content().json(loan + "false}", JsonCompareMode.STRICT));
    mvc.perform(post("/loans/{id}/return", loanId))
            .andExpect(content().json(loan + "true}", JsonCompareMode.STRICT));
}

@Test
void lendsABookOnlyOnceUnderConcurrentRequests() throws Exception {
        String url = "/books/" + newBook() + "/loans";
        Callable<Integer> borrow = () -> postJson(url, "{\"borrower\": \"Ann\"}")
                .andReturn().getResponse().getStatus();

        try (var executor = Executors.newFixedThreadPool(8)) {
            List<Integer> statuses = executor.invokeAll(IntStream.range(0, 8).mapToObj(i -> borrow).toList())
                    .stream().map(future -> future.resultNow()).toList();

            assertEquals(1, statuses.stream().filter(s -> s == 201).count(), statuses.toString());
            assertEquals(7, statuses.stream().filter(s -> s == 409).count(), statuses.toString());
        }
    }

    private ResultActions borrow(int bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private int newBook() throws Exception {
        return id(postJson("/books", "{\"title\": \"Emma\", \"author\": \"Austen\"}"));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static int id(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
