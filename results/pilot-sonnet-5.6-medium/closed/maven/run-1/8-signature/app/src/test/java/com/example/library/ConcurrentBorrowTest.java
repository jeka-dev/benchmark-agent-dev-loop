package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Different people borrowing the same book at once, over real HTTP against the running server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int BORROWERS = 32;
    private static final int ROUNDS = 50;

    @LocalServerPort
    int port;

    @Autowired
    LibraryService library;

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
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        try (var client = HttpClient.newHttpClient(); var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                Long bookId = library.addBook("Emma", "Jane Austen").getId();
                var start = new CyclicBarrier(BORROWERS);
                var responses = new ArrayList<Future<Integer>>();
                for (int i = 0; i < BORROWERS; i++) {
                    var request = HttpRequest.newBuilder(
                                    URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                            .header("Content-Type", "application/json")
                            // A new name each time, so that the loan limit never causes the 409.
                            .POST(HttpRequest.BodyPublishers.ofString(
                                    "{\"borrower\": \"reader-" + round + "-" + i + "\"}"))
                            .build();
                    responses.add(executor.submit(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    }));
                }

                var statuses = new ArrayList<Integer>();
                for (var response : responses) {
                    statuses.add(response.get(30, TimeUnit.SECONDS));
                }

                var expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
                expected.add(201);
                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
            }
        }
    }
}
