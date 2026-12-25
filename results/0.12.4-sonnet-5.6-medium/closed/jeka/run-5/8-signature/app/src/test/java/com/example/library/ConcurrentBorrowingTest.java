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
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Goes through a real HTTP server, so that requests are handled by its threads as in production. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 30;
    private static final int BORROWERS = 32;

    @LocalServerPort
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    private final HttpClient client = HttpClient.newHttpClient();

    @AfterEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void onlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        try (var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                String created = post("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}").body();
                Number bookId = JsonPath.read(created, "$.id");
                var start = new CyclicBarrier(BORROWERS);
                List<Callable<Integer>> requests = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    // Distinct names, so that the limit per borrower plays no part
                    String body = "{\"borrower\":\"borrower-" + round + "-" + i + "\"}";
                    requests.add(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return post("/books/" + bookId + "/loans", body).statusCode();
                    });
                }

                List<Integer> statuses = new ArrayList<>();
                for (var result : executor.invokeAll(requests)) {
                    statuses.add(result.get());
                }

                assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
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
