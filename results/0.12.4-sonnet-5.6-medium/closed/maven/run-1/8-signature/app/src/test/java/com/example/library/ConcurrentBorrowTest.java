package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many people borrowing the same book at once, over real HTTP. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int ROUNDS = 100;
    private static final int PEOPLE = 20;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @LocalServerPort
    int port;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient();
             var executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
                var start = new CyclicBarrier(PEOPLE);

                List<Callable<Integer>> attempts = new ArrayList<>();
                for (int person = 0; person < PEOPLE; person++) {
                    // Different borrowers, so that the three-loan limit plays no part.
                    var request = HttpRequest
                            .newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(
                                    "{\"borrower\":\"person-" + round + "-" + person + "\"}"))
                            .build();
                    attempts.add(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    });
                }

                List<Integer> statuses = new ArrayList<>();
                for (var result : executor.invokeAll(attempts)) {
                    statuses.add(result.get());
                }

                assertThat(statuses).as("round %d", round)
                        .containsOnly(201, 409)
                        .containsOnlyOnce(201);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
            }
        }
    }
}
