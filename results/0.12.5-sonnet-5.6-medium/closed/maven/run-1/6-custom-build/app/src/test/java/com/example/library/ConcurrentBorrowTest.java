package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many people borrowing the same book at once, over real HTTP connections to a running server. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int PEOPLE = 32;

    @LocalServerPort
    int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            var created = client.send(
                    post("/books", "{\"title\":\"Dune\",\"author\":\"Herbert\"}"),
                    HttpResponse.BodyHandlers.ofString());
            int bookId = JsonPath.read(created.body(), "$.id");

            var responses = new ArrayList<CompletableFuture<HttpResponse<Void>>>();
            for (int person = 0; person < PEOPLE; person++) {
                // a new name every time, so that the limit of loans per borrower never plays a part
                String body = "{\"borrower\":\"person-" + round + "-" + person + "\"}";
                responses.add(client.sendAsync(
                        post("/books/" + bookId + "/loans", body), HttpResponse.BodyHandlers.discarding()));
            }
            var statuses = responses.stream().map(response -> response.join().statusCode()).toList();

            assertThat(statuses)
                    .as("round %d", round)
                    .containsOnly(201, 409)
                    .containsOnlyOnce(201)
                    .hasSize(PEOPLE);
        }
    }

    private HttpRequest post(String path, String json) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
    }
}
