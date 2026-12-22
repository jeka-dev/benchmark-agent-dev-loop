package com.example.library;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/** Sends simultaneous requests to the real server, many times as a race doesn't show up every time. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentLoansIT {

    private static final int ROUNDS = 50;

    private static final int BORROWERS = 16;

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private LibraryService library;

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
    void onlyOneBorrowerGetsTheBook() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = library.addBook("Book " + round, "Someone").getId();

                List<Integer> statuses = runSimultaneously(executor, borrowRequests(client, bookId, round));

                assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
                assertThat(library.getBook(bookId).isAvailable()).isFalse();
            }
        }
    }

    @Test
    void onlyOneBorrowerGetsTheBookWhileItIsReturned() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 2)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = library.addBook("Book " + round, "Someone").getId();
                long loanId = library.borrowBook(bookId, "First of round " + round).getId();
                List<Callable<Integer>> requests = borrowRequests(client, bookId, round);
                requests.addAll(Collections.nCopies(2, () -> post(client, "/loans/" + loanId + "/return", "")));

                List<Integer> statuses = runSimultaneously(executor, requests);

                List<Integer> borrowed = statuses.subList(0, BORROWERS);
                assertThat(borrowed).as("round %d", round).isSubsetOf(201, 409);
                int newLoans = Collections.frequency(borrowed, 201);
                assertThat(newLoans).as("new loans in round %d", round).isLessThanOrEqualTo(1);
                assertThat(statuses.subList(BORROWERS, statuses.size())).as("returns in round %d", round)
                        .containsExactlyInAnyOrder(200, 409);
                assertThat(library.getBook(bookId).isAvailable()).isEqualTo(newLoans == 0);
            }
        }
    }

    /** One request per borrower, all different so that the limit of loans per borrower plays no role. */
    private List<Callable<Integer>> borrowRequests(HttpClient client, long bookId, int round) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String body = "{\"borrower\": \"Borrower %d of round %d\"}".formatted(i, round);
            requests.add(() -> post(client, "/books/" + bookId + "/loans", body));
        }
        return requests;
    }

    private int post(HttpClient client, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    /** Runs the requests from as many threads, released together, and returns their results in the same order. */
    private static List<Integer> runSimultaneously(ExecutorService executor, List<Callable<Integer>> requests)
            throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            futures.add(executor.submit(() -> {
                start.await();
                return request.call();
            }));
        }
        List<Integer> results = new ArrayList<>();
        for (Future<Integer> future : futures) {
            results.add(future.get());
        }
        return results;
    }

}
