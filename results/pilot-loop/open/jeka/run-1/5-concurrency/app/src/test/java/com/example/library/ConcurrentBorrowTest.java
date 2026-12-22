package com.example.library;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Sends simultaneous requests to the real HTTP server, many times since a race does not show up every time. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrow;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 100;

    private static final int BORROWERS = 20;

    @LocalServerPort
    private int port;

    @Autowired
    private LibraryService library;

    @Autowired
    private LoanRepository loans;

    @Test
    void exactlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        expected.set(0, 201);

        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                long bookId = library.createBook("Book " + round, "Someone").getId();
                CyclicBarrier start = new CyclicBarrier(BORROWERS);
                List<Future<Integer>> responses = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    HttpRequest request = borrowRequest(bookId, "Borrower " + round + "-" + i);
                    responses.add(executor.submit(() -> {
                        start.await();
                        return client.send(request, BodyHandlers.discarding()).statusCode();
                    }));
                }

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> response : responses) {
                    statuses.add(response.get());
                }
                Collections.sort(statuses);
                assertEquals(expected, statuses, "round " + round);
                assertEquals(round, loans.count(), "loans after round " + round);
            }
        }
    }

    private HttpRequest borrowRequest(long bookId, String borrower) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"borrower\": \"" + borrower + "\"}"))
                .build();
    }

}
