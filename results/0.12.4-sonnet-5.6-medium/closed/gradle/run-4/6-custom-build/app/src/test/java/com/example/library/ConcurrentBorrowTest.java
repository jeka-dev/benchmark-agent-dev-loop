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

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;

/** Simultaneous borrow requests for one book, sent over real HTTP to the running server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 40;

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        try (var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                HttpResponse<String> book = post("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}");
                int bookId = JsonPath.read(book.body(), "$.id");
                CyclicBarrier barrier = new CyclicBarrier(BORROWERS);

                List<Future<Integer>> results = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    // A new name each time, so that the loan limit never causes a 409 here.
                    String body = "{\"borrower\":\"reader-" + round + "-" + i + "\"}";
                    results.add(executor.submit(() -> {
                        barrier.await(10, TimeUnit.SECONDS);
                        return post("/books/" + bookId + "/loans", body).statusCode();
                    }));
                }

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> result : results) {
                    statuses.add(result.get(30, TimeUnit.SECONDS));
                }
                assertThat(statuses).as("round %d", round)
                        .containsOnly(201, 409)
                        .containsOnlyOnce(201);
            }
        }
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
