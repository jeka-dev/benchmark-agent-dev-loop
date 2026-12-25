package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Simultaneous requests against a real server, so that they go through Tomcat and the connection pool. */
// A database of its own: the other test class must not share it.
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class ConcurrentBorrowTest {

    // Far more simultaneous requests than there are database connections.
    private static final int PEOPLE = 50;
    private static final int ROUNDS = 40;

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();
            int r = round;

            List<Integer> statuses = simultaneously(IntStream.range(0, PEOPLE)
                    .mapToObj(person -> borrow(bookId, "person-" + r + "-" + person))
                    .toList());

            assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        }
    }

    @Test
    void borrowingWhileTheBookIsBeingReturnedNeverFails() {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();
            long loanId = idOf(send(borrow(bookId, "first-" + round)).join());
            int r = round;

            List<HttpRequest> requests = new ArrayList<>(IntStream.range(0, PEOPLE)
                    .mapToObj(person -> borrow(bookId, "next-" + r + "-" + person))
                    .toList());
            requests.add(PEOPLE / 2, post("/loans/" + loanId + "/return", ""));
            List<Integer> statuses = simultaneously(requests);

            assertThat(statuses.remove(PEOPLE / 2)).isEqualTo(200);
            // Nobody gets it if they were all served before the return, otherwise exactly one does.
            assertThat(statuses).isSubsetOf(201, 409);
            assertThat(statuses).filteredOn(status -> status == 201).hasSizeLessThanOrEqualTo(1);
        }
    }

    /** Sends all requests without waiting for any response, and returns the statuses in request order. */
    private List<Integer> simultaneously(List<HttpRequest> requests) {
        List<CompletableFuture<HttpResponse<String>>> responses = requests.stream().map(this::send).toList();
        return new ArrayList<>(responses.stream().map(response -> response.join().statusCode()).toList());
    }

    private CompletableFuture<HttpResponse<String>> send(HttpRequest request) {
        return http.sendAsync(request, BodyHandlers.ofString());
    }

    private long createBook() {
        return idOf(send(post("/books", "{\"title\":\"Dune\",\"author\":\"Herbert\"}")).join());
    }

    private HttpRequest borrow(long bookId, String borrower) {
        return post("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private HttpRequest post(String path, String json) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(json))
                .build();
    }

    private static long idOf(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(201);
        return ((Number) JsonPath.read(response.body(), "$.id")).longValue();
    }
}
