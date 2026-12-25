package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Sends simultaneous requests to a real server, over many rounds as a race doesn't show up each time.
 * It has its own database, not to share the one of the other test contexts of the JVM.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:borrow-concurrency")
class BorrowConcurrencyTest {

    private static final int ROUNDS = 100;

    /** More than the 10 connections of the database pool. */
    private static final int PEOPLE = 16;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient http = HttpClient.newHttpClient();

    private final ExecutorService executor = Executors.newFixedThreadPool(PEOPLE + 1);

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void close() {
        executor.shutdownNow();
        http.close();
    }

    @Test
    void sameBook_exactlyOnePersonGetsIt() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = newBook();

            List<Integer> statuses = simultaneously(borrowers(round, bookId));

            assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
        }
    }

    @Test
    void sameBookWhileItIsReturned_atMostOnePersonGetsIt() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Book book = new Book("Dune", "Frank Herbert");
            Loan loan = new Loan(book, "First " + round);
            long bookId = books.save(book).getId();
            long loanId = loans.save(loan).getId();
            List<Callable<Integer>> requests = new ArrayList<>(borrowers(round, bookId));
            requests.add(() -> post("/loans/" + loanId + "/return", ""));

            List<Integer> statuses = simultaneously(requests);

            assertThat(statuses.removeLast()).as("return of round %d", round).isEqualTo(200);
            assertThat(statuses).as("round %d", round).isSubsetOf(201, 409);
            int borrowed = Collections.frequency(statuses, 201);
            assertThat(borrowed).as("round %d", round).isLessThanOrEqualTo(1);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(borrowed == 0);
        }
    }

    private long newBook() {
        return books.save(new Book("Dune", "Frank Herbert")).getId();
    }

    /** Different people, so that the limit of loans per borrower doesn't interfere. */
    private List<Callable<Integer>> borrowers(int round, long bookId) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < PEOPLE; i++) {
            String body = "{\"borrower\": \"Person %d-%d\"}".formatted(round, i);
            requests.add(() -> post("/books/" + bookId + "/loans", body));
        }
        return requests;
    }

    private List<Integer> simultaneously(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            futures.add(executor.submit(() -> {
                start.await();
                return request.call();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get());
        }
        return statuses;
    }

    private int post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
        return http.send(request, BodyHandlers.discarding()).statusCode();
    }
}
