package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;

/** Several people borrowing the same book at the very same moment, through a real server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int PEOPLE = 32;

    @LocalServerPort
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        try (var executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                String created = post("/books", "{\"title\":\"Emma\",\"author\":\"Austen\"}").body();
                int bookId = JsonPath.read(created, "$.id");
                var start = new CyclicBarrier(PEOPLE);
                var requests = new ArrayList<Future<Integer>>();
                for (int person = 0; person < PEOPLE; person++) {
                    // Distinct names, so that the limit of loans per borrower doesn't come into play
                    String body = "{\"borrower\":\"person-" + round + "-" + person + "\"}";
                    requests.add(executor.submit(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return post("/books/" + bookId + "/loans", body).statusCode();
                    }));
                }

                var statuses = new ArrayList<Integer>();
                for (var request : requests) {
                    statuses.add(request.get(30, TimeUnit.SECONDS));
                }

                assertThat(statuses).as("round %d", round)
                        .containsOnly(201, 409)
                        .containsOnlyOnce(201);
            }
        }
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
