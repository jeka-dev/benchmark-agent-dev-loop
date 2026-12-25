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
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Simultaneous loans of one book, through the real HTTP server. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 100;
    private static final int PEOPLE = 20;

    @LocalServerPort
    int port;

    @Autowired
    LoanRepository loans;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        try (var executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                String book = post("/books", "{\"title\":\"Dune\",\"author\":\"Herbert\"}").body();
                int bookId = JsonPath.read(book, "$.id");

                var barrier = new CyclicBarrier(PEOPLE);
                List<Callable<Integer>> borrows = new ArrayList<>();
                for (int person = 0; person < PEOPLE; person++) {
                    // A new name each time, so that the loan limit never interferes
                    String body = "{\"borrower\":\"reader-" + round + "-" + person + "\"}";
                    borrows.add(() -> {
                        barrier.await(10, TimeUnit.SECONDS);
                        return post("/books/" + bookId + "/loans", body).statusCode();
                    });
                }

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> result : executor.invokeAll(borrows)) {
                    statuses.add(result.get());
                }

                assertThat(statuses).as("round %d", round)
                        .containsOnly(201, 409)
                        .containsOnlyOnce(201);
            }
        }
        assertThat(loans.count()).isEqualTo(ROUNDS);
    }

    private HttpResponse<String> post(String path, String body) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
