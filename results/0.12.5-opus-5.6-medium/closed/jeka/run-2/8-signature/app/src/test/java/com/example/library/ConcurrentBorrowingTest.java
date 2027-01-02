package com.example.library;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Sends simultaneous requests to the real HTTP server, many times as a race does not show up on each attempt. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 100;
    private static final int BORROWERS = 16;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private LibraryService library;

    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        expected.set(0, 201);

        try (var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = library.addBook("Dune", "Frank Herbert").getId();

                List<Integer> statuses = runSimultaneously(executor, borrowings(round, bookId, BORROWERS));

                Collections.sort(statuses);
                assertEquals(expected, statuses, "round " + round);
                assertEquals(round + 1, loans.count(), "one loan per book");
            }
        }
    }

    @Test
    void atMostOneBorrowerGetsABookBeingReturned() throws Exception {
        try (var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = library.addBook("Dune", "Frank Herbert").getId();
                long loanId = library.borrowBook(bookId, "First " + round).getId();
                List<Callable<Integer>> requests = borrowings(round, bookId, BORROWERS - 1);
                requests.add(() -> post("/loans/" + loanId + "/return", ""));

                List<Integer> statuses = runSimultaneously(executor, requests);

                assertEquals(200, statuses.removeLast(), "return, round " + round);
                int borrowed = Collections.frequency(statuses, 201);
                assertTrue(borrowed <= 1, "round " + round + ": " + statuses);
                assertEquals(statuses.size() - borrowed, Collections.frequency(statuses, 409),
                        "round " + round + ": " + statuses);
                assertEquals(borrowed == 0, library.getBook(bookId).isAvailable(), "round " + round);
            }
        }
    }

    /** Each borrower is a different one, so that the limit of loans per borrower doesn't matter. */
    private List<Callable<Integer>> borrowings(int round, long bookId, int count) {
        List<Callable<Integer>> borrowings = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String body = "{\"borrower\": \"Borrower " + round + "-" + i + "\"}";
            borrowings.add(() -> post("/books/" + bookId + "/loans", body));
        }
        return borrowings;
    }

    private static List<Integer> runSimultaneously(ExecutorService executor, List<Callable<Integer>> requests)
            throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            futures.add(executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return request.call();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get(30, TimeUnit.SECONDS));
        }
        return statuses;
    }

    private int post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, BodyHandlers.discarding()).statusCode();
    }
}
