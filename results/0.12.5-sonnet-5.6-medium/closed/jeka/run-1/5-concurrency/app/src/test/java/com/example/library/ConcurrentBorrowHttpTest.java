package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;

/** Several people borrowing the same book at the same moment, over real HTTP connections. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext
class ConcurrentBorrowHttpTest {

    private static final int PEOPLE = 20;
    private static final int ROUNDS = 100;

    @LocalServerPort
    int port;

    @Autowired
    LoanRepository loans;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        try (var executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                String book = post("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}").body();
                int bookId = JsonPath.read(book, "$.id");
                CyclicBarrier sameMoment = new CyclicBarrier(PEOPLE);
                List<Future<Integer>> futures = new ArrayList<>();
                for (int person = 0; person < PEOPLE; person++) {
                    String body = "{\"borrower\":\"Person " + round + "-" + person + "\"}";
                    futures.add(executor.submit(() -> {
                        sameMoment.await(10, TimeUnit.SECONDS);
                        return post("/books/" + bookId + "/loans", body).statusCode();
                    }));
                }
                List<Integer> statuses = new ArrayList<>();
                for (var future : futures) {
                    statuses.add(future.get(30, TimeUnit.SECONDS));
                }

                List<Integer> expected = new ArrayList<>(Collections.nCopies(PEOPLE - 1, 409));
                expected.add(201);
                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
            }
        }
        // one loan per book, also in the database
        assertThat(loans.count()).isEqualTo(ROUNDS);
    }

    private HttpResponse<String> post(String path, String body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
