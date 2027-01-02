package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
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
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many people borrowing the same book at the same moment, over real HTTP. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int PEOPLE = 40;

    @LocalServerPort
    int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        try (var pool = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                String book = send("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}").body();
                int bookId = JsonPath.read(book, "$.id");
                var start = new CyclicBarrier(PEOPLE);

                List<Future<Integer>> requests = new ArrayList<>();
                for (int person = 0; person < PEOPLE; person++) {
                    // Everyone is a different borrower, so that the loan limit plays no part.
                    String body = "{\"borrower\":\"reader-" + round + "-" + person + "\"}";
                    requests.add(pool.submit(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return send("/books/" + bookId + "/loans", body).statusCode();
                    }));
                }
                List<Integer> statuses = new ArrayList<>();
                for (var request : requests) {
                    statuses.add(request.get(30, TimeUnit.SECONDS));
                }

                assertThat(statuses).as("round %d", round)
                        .containsOnly(201, 409)
                        .containsOnlyOnce(201);
            }
        }
    }

    private HttpResponse<String> send(String path, String json) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
