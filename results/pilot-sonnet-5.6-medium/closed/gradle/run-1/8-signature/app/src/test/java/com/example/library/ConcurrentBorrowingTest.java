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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Races borrow requests against the real server, over HTTP. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 100;
    private static final int BORROWERS = 20;

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Test
    void onlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();

            List<Integer> statuses = atTheSameMoment(borrowRequests(bookId, round));

            assertThat(statuses).as("round %d", round)
                    .containsOnly(201, 409)
                    .containsOnlyOnce(201);
        }
    }

    @Test
    void borrowersRacingAReturnGetTheBookAtMostOnce() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();
            HttpResponse<String> loan = post("/books/" + bookId + "/loans", "{\"borrower\": \"First " + round + "\"}");
            long loanId = id(loan);

            var requests = new ArrayList<>(borrowRequests(bookId, round));
            requests.add(BORROWERS / 2, () -> post("/loans/" + loanId + "/return", "").statusCode());
            List<Integer> statuses = atTheSameMoment(requests);

            assertThat(statuses.remove(BORROWERS / 2)).as("return, round %d", round).isEqualTo(200);
            // All may be refused, if they all arrive before the return.
            assertThat(statuses).as("round %d", round).isSubsetOf(201, 409).filteredOn(s -> s == 201)
                    .hasSizeLessThanOrEqualTo(1);
        }
    }

    private List<Callable<Integer>> borrowRequests(long bookId, int round) {
        var requests = new ArrayList<Callable<Integer>>();
        for (int i = 0; i < BORROWERS; i++) {
            // Distinct names, so that the limit of loans per borrower plays no part.
            String body = "{\"borrower\": \"Reader " + round + "-" + i + "\"}";
            requests.add(() -> post("/books/" + bookId + "/loans", body).statusCode());
        }
        return requests;
    }

    /** Runs each request on its own thread, all released together, and returns the statuses in order. */
    private static List<Integer> atTheSameMoment(List<Callable<Integer>> requests) throws Exception {
        var barrier = new CyclicBarrier(requests.size());
        try (var executor = Executors.newFixedThreadPool(requests.size())) {
            var futures = new ArrayList<Future<Integer>>();
            for (var request : requests) {
                futures.add(executor.submit(() -> {
                    barrier.await(10, TimeUnit.SECONDS);
                    return request.call();
                }));
            }
            var statuses = new ArrayList<Integer>();
            for (var future : futures) {
                statuses.add(future.get(30, TimeUnit.SECONDS));
            }
            return statuses;
        }
    }

    private long createBook() throws Exception {
        return id(post("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}"));
    }

    private static long id(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(201);
        Number id = JsonPath.read(response.body(), "$.id");
        return id.longValue();
    }

    private HttpResponse<String> post(String path, String body) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
