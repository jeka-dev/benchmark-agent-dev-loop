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

/** Sends simultaneous requests to a real server, many times since a race condition does not show up each time. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 20;

    @LocalServerPort
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 1);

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
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

            List<Integer> statuses = sendTogether(borrowRequests(bookId, round));

            assertThat(statuses).as("round %d", round)
                    .containsOnlyOnce(201)
                    .containsOnly(201, 409);
            assertThat(loans.count()).isEqualTo(round + 1);
        }
    }

    @Test
    void atMostOneBorrowerGetsABookBeingReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Book book = new Book("Dune", "Frank Herbert");
            book.setAvailable(false);
            book = books.save(book);
            long loanId = loans.save(new Loan(book, "Previous borrower")).getId();
            List<Callable<Integer>> requests = borrowRequests(book.getId(), round);
            requests.addFirst(() -> post("/loans/" + loanId + "/return", ""));

            List<Integer> statuses = sendTogether(requests);

            assertThat(statuses.getFirst()).as("return, round %d", round).isEqualTo(200);
            List<Integer> borrowStatuses = statuses.subList(1, statuses.size());
            assertThat(borrowStatuses).as("round %d", round).isSubsetOf(201, 409);
            int borrowed = Collections.frequency(borrowStatuses, 201);
            assertThat(borrowed).as("round %d", round).isLessThanOrEqualTo(1);
            assertThat(books.findById(book.getId()).orElseThrow().isAvailable()).isEqualTo(borrowed == 0);
        }
    }

    private List<Callable<Integer>> borrowRequests(long bookId, int round) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String body = "{\"borrower\": \"Borrower " + round + "-" + i + "\"}";
            requests.add(() -> post("/books/" + bookId + "/loans", body));
        }
        return requests;
    }

    private List<Integer> sendTogether(List<Callable<Integer>> requests) throws Exception {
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
