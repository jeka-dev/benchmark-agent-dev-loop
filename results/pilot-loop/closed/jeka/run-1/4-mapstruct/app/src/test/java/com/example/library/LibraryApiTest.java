package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.Loan;
import com.example.library.loan.LoanRepository;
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
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

        assertThat(books.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\"}",
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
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
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"Frank Herbert\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void reportsMissingValueBeforeTooLongOne() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"\"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void listsNoBookWhenLibraryIsEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listsBooks() throws Exception {
        long dune = existingBook("Dune");
        long emma = existingBook("Emma");
        existingLoan(emma);

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].available").value(false));
    }

    @Test
    void getsBook() throws Exception {
        long id = existingBook("Dune");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Some Author"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void doesNotGetUnknownBook() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        long bookId = existingBook("Dune");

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
    void doesNotBorrowBookOnLoan() throws Exception {
        long bookId = existingBook("Dune");
        existingLoan(bookId);

        borrow(bookId).andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void doesNotBorrowUnknownBook() throws Exception {
        borrow(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}", "{\"borrower\": null}"})
    void rejectsMissingBorrower(String body) throws Exception {
        long bookId = existingBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(bookId, true);
    }

    @Test
    void returnsBook() throws Exception {
        long bookId = existingBook("Dune");
        long loanId = existingLoan(bookId);

        giveBack(loanId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Bob"))
                .andExpect(jsonPath("$.returned").value(true));

        expectAvailable(bookId, true);
    }

    @Test
    void doesNotReturnLoanTwice() throws Exception {
        long bookId = existingBook("Dune");
        long loanId = existingLoan(bookId);
        giveBack(loanId).andExpect(status().isOk());
        borrow(bookId).andExpect(status().isCreated());

        giveBack(loanId).andExpect(status().isConflict());

        expectAvailable(bookId, false); // still held by the second borrower
    }

    @Test
    void doesNotReturnUnknownLoan() throws Exception {
        giveBack(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void lendsBookOnlyOnceToConcurrentBorrowers() throws Exception {
        long bookId = existingBook("Dune");

        List<Integer> statuses = concurrently(8, () -> borrow(bookId).andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnlyOnce(201).containsOnly(201, 409);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void doesNotLendMoreThanThreeBooksToSameBorrower() throws Exception {
        borrow(existingBook("Book 1"), "Alice").andExpect(status().isCreated());
        borrow(existingBook("Book 2"), "ALICE").andExpect(status().isCreated());
        borrow(existingBook("Book 3"), "alice").andExpect(status().isCreated());
        long fourth = existingBook("Book 4");

        borrow(fourth, "aLiCe").andExpect(status().isConflict());

        expectAvailable(fourth, true);
        assertThat(loans.count()).isEqualTo(3);
        borrow(fourth, "Bob").andExpect(status().isCreated()); // the limit is per borrower
    }

    @Test
    void lendsAgainAfterReturn() throws Exception {
        long firstLoan = existingLoan(existingBook("Book 1"));
        existingLoan(existingBook("Book 2"));
        existingLoan(existingBook("Book 3"));
        long fourth = existingBook("Book 4");
        borrow(fourth, "Bob").andExpect(status().isConflict());

        giveBack(firstLoan).andExpect(status().isOk());

        borrow(fourth, "Bob").andExpect(status().isCreated());
        borrow(existingBook("Book 5"), "Bob").andExpect(status().isConflict());
    }

    @Test
    void appliesLimitToConcurrentLoans() throws Exception {
        Queue<Long> bookIds = new ConcurrentLinkedQueue<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(existingBook("Book " + i));
        }

        List<Integer> statuses = concurrently(8,
                () -> borrow(bookIds.remove(), "Alice").andReturn().getResponse().getStatus());

        assertThat(statuses).containsExactlyInAnyOrder(201, 201, 201, 409, 409, 409, 409, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    private long existingBook(String title) {
        return books.save(new Book(title, "Some Author")).getId();
    }

    private long existingLoan(long bookId) {
        Book book = books.findById(bookId).orElseThrow();
        Loan loan = new Loan(book, "Bob");
        books.save(book);
        return loans.save(loan).getId();
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private ResultActions giveBack(long loanId) throws Exception {
        return mvc.perform(post("/loans/{id}/return", loanId));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private static <T> List<T> concurrently(int count, Callable<T> task) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(count)) {
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

}
