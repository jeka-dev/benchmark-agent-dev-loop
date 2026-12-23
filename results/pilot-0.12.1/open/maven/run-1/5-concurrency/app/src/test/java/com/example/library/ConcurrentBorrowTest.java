package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Many people going for the same book at the same moment, through the real HTTP server. A race does
 * not show up every time, hence the repeated rounds. Uses its own database because the other test
 * classes keep theirs open in the same JVM.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrow;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 30;
    private static final int BORROWERS = 16;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Test
    void exactlyOneOfSeveralSimultaneousBorrowersGetsTheBook() {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

            List<Integer> statuses = join(borrowAll(bookId));

            assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
            assertThat(activeLoans(bookId)).as("active loans in round %d", round).isEqualTo(1);
            assertThat(isAvailable(bookId)).isFalse();
        }
    }

    @Test
    void atMostOneBorrowerGetsTheBookWhileItIsBeingReturned() {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
            Number loanId = JsonPath.read(borrow(bookId, "First " + bookId).join().body(), "$.id");

            List<CompletableFuture<HttpResponse<String>>> borrows = borrowAll(bookId);
            borrows.add(BORROWERS / 2, post("/loans/" + loanId + "/return", ""));
            List<Integer> statuses = join(borrows);

            int borrowed = Collections.frequency(statuses, 201);
            assertThat(statuses).as("round %d", round).containsOnlyOnce(200);
            assertThat(borrowed).as("successful borrows in round %d", round).isLessThanOrEqualTo(1);
            assertThat(Collections.frequency(statuses, 409)).isEqualTo(BORROWERS - borrowed);
            assertThat(activeLoans(bookId)).isEqualTo(borrowed);
            assertThat(isAvailable(bookId)).isEqualTo(borrowed == 0);
        }
    }

    /** Different borrowers each time, so that the limit of loans per borrower never plays a part. */
    private List<CompletableFuture<HttpResponse<String>>> borrowAll(long bookId) {
        List<CompletableFuture<HttpResponse<String>>> responses = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            responses.add(borrow(bookId, "Borrower " + bookId + "-" + i));
        }
        return responses;
    }

    private CompletableFuture<HttpResponse<String>> borrow(long bookId, String borrower) {
        return post("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private CompletableFuture<HttpResponse<String>> post(String path, String body) {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
        return http.sendAsync(request, BodyHandlers.ofString());
    }

    private static List<Integer> join(List<CompletableFuture<HttpResponse<String>>> responses) {
        return responses.stream().map(response -> response.join().statusCode()).toList();
    }

    private long activeLoans(long bookId) {
        return loans.findAll().stream()
                .filter(loan -> loan.getBook().getId() == bookId && !loan.isReturned())
                .count();
    }

    private boolean isAvailable(long bookId) {
        return books.findById(bookId).orElseThrow().isAvailable();
    }
}
