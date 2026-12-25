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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many people borrowing the same book at once, over real HTTP against the embedded server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int PEOPLE = 32;

    @LocalServerPort
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        try (var executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                HttpResponse<String> created = post("/books", "{\"title\":\"Dune\",\"author\":\"Herbert\"}");
                assertThat(created.statusCode()).isEqualTo(201);
                long bookId = ((Number) JsonPath.read(created.body(), "$.id")).longValue();

                var start = new CountDownLatch(1);
                List<Future<Integer>> requests = new ArrayList<>();
                for (int person = 0; person < PEOPLE; person++) {
                    // Different names, so that the limit per borrower plays no part.
                    String body = "{\"borrower\":\"reader-" + round + "-" + person + "\"}";
                    requests.add(executor.submit(() -> {
                        start.await();
                        return post("/books/" + bookId + "/loans", body).statusCode();
                    }));
                }
                start.countDown();

                List<Integer> statuses = new ArrayList<>();
                for (var request : requests) {
                    statuses.add(request.get());
                }
                var expected = new ArrayList<>(Collections.nCopies(PEOPLE - 1, 409));
                expected.add(201);
                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
            }
        }
    }

    private HttpResponse<String> post(String path, String json) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
