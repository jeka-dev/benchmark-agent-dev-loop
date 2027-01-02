package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Simultaneous borrows of one book, through a real server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowHttpTest {

    private static final int ROUNDS = 100;
    private static final int BORROWERS = 32;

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
    void onlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        try (var client = HttpClient.newHttpClient();
             var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                Long bookId = books.save(new Book("Dune", "Herbert")).getId();
                var start = new CyclicBarrier(BORROWERS);
                List<Callable<Integer>> attempts = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    // Distinct borrowers, so that the loan limit never applies
                    var request = HttpRequest.newBuilder(
                                    URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\":\"" + round + "-" + i + "\"}"))
                            .build();
                    attempts.add(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    });
                }

                List<Integer> statuses = executor.invokeAll(attempts).stream().map(Future::resultNow).toList();

                List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
                expected.add(201);
                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("round %d", round).isEqualTo(round + 1);
            }
        }
    }
}
