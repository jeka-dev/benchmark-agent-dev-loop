package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many people borrowing the same book at the same moment, over real HTTP. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 50;

    @LocalServerPort
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Test
    void exactlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        try (var client = HttpClient.newHttpClient();
             var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
                var barrier = new CyclicBarrier(BORROWERS);
                int r = round;

                // Every borrower is different, so the loan limit cannot be what refuses them.
                List<CompletableFuture<Integer>> responses = IntStream.range(0, BORROWERS)
                        .mapToObj(i -> CompletableFuture.supplyAsync(() -> {
                            try {
                                barrier.await(10, TimeUnit.SECONDS);
                                return borrow(client, bookId, "borrower-" + r + "-" + i);
                            } catch (Exception e) {
                                throw new IllegalStateException(e);
                            }
                        }, executor))
                        .toList();
                List<Integer> statuses = responses.stream().map(CompletableFuture::join).toList();

                assertThat(statuses).as("round %d", round)
                        .containsOnlyOnce(201)
                        .containsOnly(201, 409);
            }
        }
        assertThat(loans.count()).isEqualTo(ROUNDS);
    }

    private int borrow(HttpClient client, long bookId, String borrower) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\":\"" + borrower + "\"}"))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
