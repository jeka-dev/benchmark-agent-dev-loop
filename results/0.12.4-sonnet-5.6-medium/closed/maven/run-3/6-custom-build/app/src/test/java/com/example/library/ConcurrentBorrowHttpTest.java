package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Different people borrow the same book at the same moment, over real HTTP. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowHttpTest {

    private static final int ROUNDS = 100;
    private static final int PEOPLE = 20;

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @Autowired
    LibraryService library;

    @Test
    void exactlyOnePersonGetsTheBook() throws IOException, InterruptedException {
        for (int round = 0; round < ROUNDS; round++) {
            Long bookId = library.addBook("Dune", "Herbert").getId();
            String prefix = "person-" + round + "-";

            List<CompletableFuture<Integer>> requests = IntStream.range(0, PEOPLE)
                    // A name of their own each, so that the limit per borrower plays no part.
                    .mapToObj(person -> borrow(bookId, prefix + person))
                    .toList();
            List<Integer> statuses = requests.stream().map(CompletableFuture::join).toList();

            assertThat(statuses).as("round %d", round)
                    .containsOnly(201, 409)
                    .containsOnlyOnce(201);
        }
    }

    private CompletableFuture<Integer> borrow(Long bookId, String borrower) {
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\":\"" + borrower + "\"}"))
                .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .thenApply(HttpResponse::statusCode);
    }
}
