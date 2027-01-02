package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Goes through a real server, so that requests compete as they do in production. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 20;

    @LocalServerPort
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Test
    void onlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        try (var client = HttpClient.newHttpClient(); var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
                long loansBefore = loans.count();
                var start = new CyclicBarrier(BORROWERS);
                var borrows = new ArrayList<Callable<Integer>>();
                for (int i = 0; i < BORROWERS; i++) {
                    // A different name each time, so that the loan limit per borrower plays no part
                    var request = HttpRequest
                            .newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                            .header("Content-Type", "application/json")
                            .POST(BodyPublishers.ofString("{\"borrower\":\"reader-" + round + "-" + i + "\"}"))
                            .build();
                    borrows.add(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return client.send(request, BodyHandlers.discarding()).statusCode();
                    });
                }

                List<Integer> statuses = new ArrayList<>();
                for (var future : executor.invokeAll(borrows)) {
                    statuses.add(future.get());
                }

                assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
                assertThat(loans.count()).as("round %d", round).isEqualTo(loansBefore + 1);
            }
        }
    }
}
