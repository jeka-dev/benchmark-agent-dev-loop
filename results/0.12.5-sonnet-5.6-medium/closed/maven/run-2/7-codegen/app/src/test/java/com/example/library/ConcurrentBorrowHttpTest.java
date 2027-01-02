package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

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

/** Different people borrow the same book at the same moment, over real HTTP connections. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowHttpTest {

    private static final int ROUNDS = 50;
    private static final int PEOPLE = 40;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Test
    void exactlyOnePersonGetsTheBook() {
        try (HttpClient client = HttpClient.newHttpClient()) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
                long loansBefore = loans.count();
                // Fresh names each round, so that the three-loan limit never plays a part.
                String prefix = "person-" + round + "-";

                List<CompletableFuture<Integer>> requests = IntStream.range(0, PEOPLE)
                        .mapToObj(person -> borrow(client, bookId, prefix + person))
                        .toList();
                List<Integer> statuses = requests.stream().map(CompletableFuture::join).toList();

                assertThat(statuses).as("round %d", round)
                        .containsOnlyOnce(201)
                        .containsOnly(201, 409);
                assertThat(loans.count() - loansBefore).as("loans created in round %d", round).isEqualTo(1);
            }
        }
    }

    private CompletableFuture<Integer> borrow(HttpClient client, long bookId, String borrower) {
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\":\"" + borrower + "\"}"))
                .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .thenApply(HttpResponse::statusCode);
    }
}
