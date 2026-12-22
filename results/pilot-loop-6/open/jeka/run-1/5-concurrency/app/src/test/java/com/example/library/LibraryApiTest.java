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
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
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
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));

        assertThat(books.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{}"
    })
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not json"})
    void rejectsMalformedJson(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"Frank Herbert\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsNoBooksWhenLibraryIsEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listsAllBooks() throws Exception {
        saveBook("Dune");
        Book borrowed = saveBook("Emma");
        borrow(borrowed.getId()).andExpect(status().isCreated());

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Emma"))
                .andExpect(jsonPath("$[1].available").value(false));
    }

    @Test
    void getsBook() throws Exception {
        Book book = saveBook("Dune");

        mvc.perform(get("/books/{id}", book.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(book.getId()))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Some Author"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsBook() throws Exception {
        Book book = saveBook("Dune");

        borrow(book.getId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(book.getId()))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));

        expectAvailable(book, false);
    }

    @Test
    void cannotBorrowBookAlreadyOnLoan() throws Exception {
        Book book = saveBook("Dune");
        borrow(book.getId()).andExpect(status().isCreated());

        borrow(book.getId()).andExpect(status().isConflict());

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void cannotBorrowUnknownBook() throws Exception {
        borrow(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \" \"}"})
    void cannotBorrowWithoutBorrower(String body) throws Exception {
        Book book = saveBook("Dune");

        postJson("/books/" + book.getId() + "/loans", body).andExpect(status().isUnprocessableContent());

        expectAvailable(book, true);
    }

    @Test
    void returnsBookWhichCanThenBeBorrowedAgain() throws Exception {
        Book book = saveBook("Dune");
        long loanId = borrowAndGetLoanId(book);

        returnLoan(loanId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(book.getId()))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        expectAvailable(book, true);
        borrow(book.getId()).andExpect(status().isCreated());
    }

    @Test
    void returningOldLoanTwiceDoesNotReleaseTheNewLoan() throws Exception {
        Book book = saveBook("Dune");
        long firstLoanId = borrowAndGetLoanId(book);
        returnLoan(firstLoanId).andExpect(status().isOk());
        borrow(book.getId()).andExpect(status().isCreated());

        returnLoan(firstLoanId).andExpect(status().isConflict());

        expectAvailable(book, false);
    }

    @Test
    void cannotReturnUnknownLoan() throws Exception {
        returnLoan(UNKNOWN_ID).andExpect(status().isNotFound());
    }

    @Test
    void cannotHaveMoreThanThreeBooksOnLoanIgnoringCase() throws Exception {
        long firstLoanId = borrowAndGetLoanId(saveBook("Book 1"));
        borrow(saveBook("Book 2").getId(), "ALICE").andExpect(status().isCreated());
        borrow(saveBook("Book 3").getId(), "alice").andExpect(status().isCreated());
        Book fourth = saveBook("Book 4");

        borrow(fourth.getId(), "aLiCe").andExpect(status().isConflict());
        expectAvailable(fourth, true);
        assertThat(loans.count()).isEqualTo(3);

        returnLoan(firstLoanId).andExpect(status().isOk());
        borrow(fourth.getId(), "aLiCe").andExpect(status().isCreated());
        borrow(saveBook("Book 5").getId(), "Alice").andExpect(status().isConflict());
    }

    @Test
    void loanLimitAppliesToEachBorrower() throws Exception {
        for (int i = 0; i < 3; i++) {
            borrow(saveBook("Book " + i).getId(), "Alice").andExpect(status().isCreated());
        }

        borrow(saveBook("Dune").getId(), "Bob").andExpect(status().isCreated());
    }

    @Test
    void onlyOneOfConcurrentRequestsBorrowsTheBook() throws Exception {
        Book book = saveBook("Dune");

        List<Integer> statuses = borrowConcurrently(Collections.nCopies(8, book));

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void concurrentRequestsCannotExceedTheLoanLimit() throws Exception {
        List<Book> differentBooks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            differentBooks.add(saveBook("Book " + i));
        }

        List<Integer> statuses = borrowConcurrently(differentBooks);

        assertThat(statuses).containsOnly(201, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    /** Alice borrows all the books at the same time. */
    private List<Integer> borrowConcurrently(List<Book> booksToBorrow) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(booksToBorrow.size())) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (Book book : booksToBorrow) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return borrow(book.getId()).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
        }
        return statuses;
    }

    private Book saveBook(String title) {
        return books.save(new Book(title, "Some Author"));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Alice");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private long borrowAndGetLoanId(Book book) throws Exception {
        borrow(book.getId()).andExpect(status().isCreated());
        return loans.findAll().stream().filter(loan -> !loan.isReturned()).map(Loan::getId).findFirst().orElseThrow();
    }

    private ResultActions returnLoan(long loanId) throws Exception {
        return mvc.perform(post("/loans/{id}/return", loanId));
    }

    private void expectAvailable(Book book, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", book.getId())).andExpect(jsonPath("$.available").value(available));
    }
}
