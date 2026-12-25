package com.example.library;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;

/** Simultaneous borrowings of one book, sent over HTTP to the running server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 50;
    // More than the database connections (10 by default), to also cover an exhausted pool
    private static final int BORROWERS = 40;

    @LocalServerPort
    int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void exactlyOneOfSimultaneousBorrowingsSucceeds() throws Exception {
        try (var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                String created = post("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}").body();
                String loans = "/books/" + JsonPath.<Integer>read(created, "$.id") + "/loans";
                CyclicBarrier start = new CyclicBarrier(BORROWERS);

                List<Future<Integer>> results = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    // Distinct names, so that the limit of loans per borrower plays no part
                    String body = "{\"borrower\":\"reader-" + round + "-" + i + "\"}";
                    results.add(executor.submit(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return post(loans, body).statusCode();
                    }));
                }
                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> result : results) {
                    statuses.add(result.get());
                }

                Map<Integer, Long> counts = statuses.stream()
                        .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
                assertEquals(Map.of(201, 1L, 409, BORROWERS - 1L), counts, "round " + round);
            }
        }
    }

    private HttpResponse<String> post(String path, String body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
