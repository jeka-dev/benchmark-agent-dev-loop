package org.example.library;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Borrows the same book at the same moment, through a real server and real connections. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class ConcurrentBorrowTest {

    private static final int BORROWERS = 20;
    private static final int ROUNDS = 50;

    @LocalServerPort
    int port;

    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @Test
    void onlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        expected.set(0, 201);

        try (ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            // Repeated on many books, as a race condition does not show up every time
            for (int round = 0; round < ROUNDS; round++) {
                HttpResponse<String> book = post("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}");
                assertThat(book.statusCode()).isEqualTo(201);
                String url = "/books/" + JsonPath.<Number>read(book.body(), "$.id") + "/loans";

                CyclicBarrier start = new CyclicBarrier(BORROWERS);
                List<Callable<Integer>> requests = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    // Distinct names, so that the limit of loans per borrower does not come into play
                    String body = "{\"borrower\": \"reader-" + round + "-" + i + "\"}";
                    requests.add(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return post(url, body).statusCode();
                    });
                }
                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> result : executor.invokeAll(requests)) {
                    statuses.add(result.get());
                }

                assertThat(statuses).as("statuses of round %d", round).containsExactlyInAnyOrderElementsOf(expected);
            }
        }
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
