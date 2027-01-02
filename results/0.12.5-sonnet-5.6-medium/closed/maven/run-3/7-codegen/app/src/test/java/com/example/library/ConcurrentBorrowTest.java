package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Races many borrowers for one book against a real server, with real HTTP connections. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int BORROWERS = 50;
    private static final int ROUNDS = 40;

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        long bookId = id(post("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}"));

        try (var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                var barrier = new CyclicBarrier(BORROWERS);
                var futures = new ArrayList<java.util.concurrent.Future<HttpResponse<String>>>();
                for (int i = 0; i < BORROWERS; i++) {
                    String body = "{\"borrower\":\"reader-" + round + "-" + i + "\"}";
                    futures.add(executor.submit(() -> {
                        barrier.await(10, TimeUnit.SECONDS);
                        return post("/books/" + bookId + "/loans", body);
                    }));
                }
                var responses = new ArrayList<HttpResponse<String>>();
                for (var future : futures) {
                    responses.add(future.get(30, TimeUnit.SECONDS));
                }

                var statuses = responses.stream().map(HttpResponse::statusCode).toList();
                assertThat(Collections.frequency(statuses, 201)).as("201s in round %d", round).isEqualTo(1);
                assertThat(Collections.frequency(statuses, 409)).as("409s in round %d", round)
                        .isEqualTo(BORROWERS - 1);

                // Give the book back, so that the next round races for the same one.
                var winner = responses.stream().filter(r -> r.statusCode() == 201).findFirst().orElseThrow();
                assertThat(post("/loans/" + id(winner) + "/return", "").statusCode()).isEqualTo(200);
            }
        }
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static long id(HttpResponse<String> response) {
        return ((Number) JsonPath.read(response.body(), "$.id")).longValue();
    }
}
