package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;

/** Many people borrow the same book at once, over real HTTP. Races are intermittent, hence the rounds. */
// A database of its own: cached test contexts would otherwise share, and drop, each other's tables.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrow")
@DirtiesContext
class ConcurrentBorrowTest {

    private static final int ROUNDS = 100;
    private static final int PEOPLE = 20;

    @LocalServerPort
    int port;

    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> post(String path, String json) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(PEOPLE, 409));
        expected.set(0, 201);

        try (var executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                String created = post("/books", "{\"title\": \"Dune\", \"author\": \"Herbert\"}").body();
                Number bookId = JsonPath.read(created, "$.id");
                var start = new CyclicBarrier(PEOPLE);

                List<Callable<Integer>> requests = new ArrayList<>();
                for (int person = 0; person < PEOPLE; person++) {
                    // Distinct names, so that the limit per borrower plays no part.
                    String json = "{\"borrower\": \"person-" + round + "-" + person + "\"}";
                    requests.add(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return post("/books/" + bookId + "/loans", json).statusCode();
                    });
                }
                List<Integer> statuses = new ArrayList<>();
                for (var future : executor.invokeAll(requests)) {
                    statuses.add(future.get());
                }

                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
            }
        }
    }
}
