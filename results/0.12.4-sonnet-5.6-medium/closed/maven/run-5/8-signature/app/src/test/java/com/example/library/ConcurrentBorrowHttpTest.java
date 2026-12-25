package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many people borrowing the same book at once, over real HTTP connections to the running server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowHttpTest {

    private static final int BORROWERS = 50;
    private static final int ROUNDS = 20;

    @LocalServerPort
    int port;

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
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient();
                var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
                CyclicBarrier start = new CyclicBarrier(BORROWERS);
                List<Future<Integer>> responses = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    // A different name every time, so that the limit per borrower plays no part.
                    HttpRequest request = borrowRequest(bookId, "borrower-" + round + "-" + i);
                    responses.add(executor.submit(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    }));
                }

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> response : responses) {
                    statuses.add(response.get(30, TimeUnit.SECONDS));
                }

                assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1L);
            }
        }
    }

    private HttpRequest borrowRequest(long bookId, String borrower) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\":\"" + borrower + "\"}"))
                .build();
    }
}
