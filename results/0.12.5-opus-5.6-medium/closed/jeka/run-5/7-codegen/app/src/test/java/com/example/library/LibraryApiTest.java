package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.UnsupportedEncodingException;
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
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiTest {

    private static final long UNKNOWN_ID = 999_999;

    @Autowired
    MockMvcTester mvc;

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
    void createsBook() {
        MvcTestResult result = post("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""");

        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson().isStrictlyEqualTo("""
                {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}""".formatted(id(result)));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \" \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}"})
    void rejectsBookWithMissingValue(String body) {
        assertThat(post("/books", body)).hasStatus(422).bodyJson().extractingPath("$.status").isEqualTo(422);
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedOrTooLongBook() {
        String tooLong = "x".repeat(256);

        assertThat(post("/books", "not json")).hasStatus(400);
        assertThat(post("/books", """
                {"title": "%s", "author": "Someone"}""".formatted(tooLong))).hasStatus(400);
        assertThat(post("/books", """
                {"title": "%s", "author": " "}""".formatted(tooLong))).hasStatus(422);
        assertThat(books.count()).isZero();
    }

    @Test
    void listsBooks() {
        assertThat(get("/books")).hasStatusOk().bodyJson().isStrictlyEqualTo("[]");

        long dune = createBook("Dune");
        long emma = createBook("Emma");

        assertThat(get("/books")).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                [{"id": %d, "title": "Dune", "author": "Someone", "available": true},
                 {"id": %d, "title": "Emma", "author": "Someone", "available": true}]""".formatted(dune, emma));
    }

    @Test
    void getsBook() {
        long id = createBook("Dune");

        assertThat(get("/books/" + id)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"id": %d, "title": "Dune", "author": "Someone", "available": true}""".formatted(id));
        assertThat(get("/books/" + UNKNOWN_ID)).hasStatus(404);
    }

    @Test
    void borrowsThenReturnsBook() {
        long bookId = createBook("Dune");

        MvcTestResult loan = borrow(bookId);
        assertThat(loan).hasStatus(201);
        long loanId = id(loan);
        assertThat(loan).bodyJson().isStrictlyEqualTo("""
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": false}""".formatted(loanId, bookId));
        assertAvailable(bookId, false);

        assertThat(borrow(bookId)).hasStatus(409);

        assertThat(returnLoan(loanId)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"id": %d, "bookId": %d, "borrower": "Alice", "returned": true}""".formatted(loanId, bookId));
        assertAvailable(bookId, true);

        assertThat(borrow(bookId)).hasStatus(201);

        // Returning the first loan again must not release the book of the second one
        assertThat(returnLoan(loanId)).hasStatus(409);
        assertAvailable(bookId, false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"  \"}"})
    void rejectsMissingBorrower(String body) {
        long bookId = createBook("Dune");

        assertThat(post("/books/" + bookId + "/loans", body)).hasStatus(422);
        assertAvailable(bookId, true);
    }

    @Test
    void rejectsUnknownBookAndLoan() {
        assertThat(borrow(UNKNOWN_ID)).hasStatus(404);
        assertThat(returnLoan(UNKNOWN_ID)).hasStatus(404);
    }

    @Test
    void lendsBookOnlyOnceToConcurrentBorrowers() throws Exception {
        long bookId = createBook("Dune");
        Callable<Integer> borrowing = () -> borrow(bookId).getResponse().getStatus();

        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> status : executor.invokeAll(Collections.nCopies(8, borrowing))) {
                statuses.add(status.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void limitsLoansPerBorrowerIgnoringCase() {
        long firstLoan = id(borrow(createBook("A"), "Zoé"));
        assertThat(borrow(createBook("B"), "ZOÉ")).hasStatus(201);
        assertThat(borrow(createBook("C"), "zoé")).hasStatus(201);

        long fourth = createBook("D");
        assertThat(borrow(fourth, "zOé")).hasStatus(409);
        assertAvailable(fourth, true);
        assertThat(borrow(createBook("E"), "Bob")).hasStatus(201);

        assertThat(returnLoan(firstLoan)).hasStatusOk();
        assertThat(borrow(fourth, "Zoé")).hasStatus(201);
        assertThat(borrow(createBook("F"), "Zoé")).hasStatus(409);
    }

    @Test
    void limitsConcurrentLoansOfSameBorrower() throws Exception {
        List<Callable<Integer>> borrowings = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i);
            borrowings.add(() -> borrow(bookId).getResponse().getStatus());
        }

        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> status : executor.invokeAll(borrowings)) {
                statuses.add(status.get());
            }
        }

        assertThat(statuses).containsExactlyInAnyOrder(201, 201, 201, 409, 409, 409, 409, 409);
        assertThat(loans.count()).isEqualTo(3);
    }

    private void assertAvailable(long bookId, boolean available) {
        assertThat(get("/books/" + bookId)).hasStatusOk()
                .bodyJson().extractingPath("$.available").isEqualTo(available);
    }

    private long createBook(String title) {
        return id(post("/books", """
                {"title": "%s", "author": "Someone"}""".formatted(title)));
    }

    private MvcTestResult borrow(long bookId) {
        return borrow(bookId, "Alice");
    }

    private MvcTestResult borrow(long bookId, String borrower) {
        return post("/books/" + bookId + "/loans", """
                {"borrower": "%s"}""".formatted(borrower));
    }

    private MvcTestResult returnLoan(long loanId) {
        return mvc.post().uri("/loans/" + loanId + "/return").exchange();
    }

    private MvcTestResult get(String uri) {
        return mvc.get().uri(uri).exchange();
    }

    private MvcTestResult post(String uri, String body) {
        return mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private static long id(MvcTestResult result) {
        try {
            return JsonPath.<Number>read(result.getResponse().getContentAsString(), "$.id").longValue();
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
