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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many clients borrow the same book at the same moment, over real HTTP. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class ConcurrentBorrowTest {

    private static final int CLIENTS = 32;
    private static final int ROUNDS = 50;

    @LocalServerPort
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Test
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        try (var client = HttpClient.newHttpClient(); var pool = Executors.newFixedThreadPool(CLIENTS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Herbert")).getId();
                var start = new CyclicBarrier(CLIENTS);
                List<Callable<Integer>> requests = new ArrayList<>();
                for (int i = 0; i < CLIENTS; i++) {
                    // Different borrowers, so that the loan limit cannot be what refuses them.
                    var request = HttpRequest.newBuilder(
                                    URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\":\"r" + round + "-" + i + "\"}"))
                            .build();
                    requests.add(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    });
                }

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> response : pool.invokeAll(requests)) {
                    statuses.add(response.get());
                }

                List<Integer> expected = new ArrayList<>(Collections.nCopies(CLIENTS - 1, 409));
                expected.add(201);
                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.findAll()).filteredOn(loan -> loan.getBookId() == bookId).hasSize(1);
            }
        }
    }
}
