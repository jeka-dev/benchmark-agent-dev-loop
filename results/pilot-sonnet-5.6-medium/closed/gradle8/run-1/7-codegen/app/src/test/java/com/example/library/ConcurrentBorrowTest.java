package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Simultaneous borrows of one book, sent over real HTTP to the embedded server. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 40;
    private static final int BORROWERS = 50;

    @LocalServerPort
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        try (var client = HttpClient.newHttpClient();
                var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Emma", "Jane Austen")).getId();
                var start = new CyclicBarrier(BORROWERS);
                int currentRound = round;

                var attempts = IntStream.range(0, BORROWERS).mapToObj(i -> executor.submit(() -> {
                    // A different borrower each time, so that the loan limit plays no part.
                    var request = HttpRequest
                            .newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(
                                    "{\"borrower\":\"reader-" + currentRound + "-" + i + "\"}"))
                            .build();
                    start.await(10, TimeUnit.SECONDS);
                    return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                })).toList();

                List<Integer> statuses = new ArrayList<>();
                for (var attempt : attempts) {
                    statuses.add(attempt.get(30, TimeUnit.SECONDS));
                }
                var expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
                expected.add(201);
                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
            }
        }
    }
}
