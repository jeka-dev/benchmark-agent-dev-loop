package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;

/** Several people borrowing the same book at the same moment, over real HTTP connections to a running server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 25;
    private static final int PEOPLE = 40;

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Test
    void exactlyOnePersonGetsTheBookAndTheOthersGetAConflict() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            HttpResponse<String> created = post("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}");
            assertThat(created.statusCode()).isEqualTo(201);
            Number bookId = JsonPath.read(created.body(), "$.id");

            List<Integer> expected = new ArrayList<>(Collections.nCopies(PEOPLE, 409));
            expected.set(0, 201);
            assertThat(borrowAtOnce("/books/" + bookId + "/loans", round))
                    .as("statuses in round %d", round)
                    .containsExactlyInAnyOrderElementsOf(expected);
        }
    }

    private List<Integer> borrowAtOnce(String path, int round) throws Exception {
        CountDownLatch ready = new CountDownLatch(PEOPLE);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(PEOPLE)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (int person = 0; person < PEOPLE; person++) {
                // Everyone is a different borrower, so the loan limit plays no part.
                String body = "{\"borrower\":\"person-" + round + "-" + person + "\"}";
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return post(path, body).statusCode();
                }));
            }
            ready.await();
            start.countDown();

            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            return statuses;
        }
    }

    private HttpResponse<String> post(String path, String body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
