package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

/** Simultaneous borrows of one book, through a real server so that requests are processed in parallel. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowHttpTest {

    private static final int ROUNDS = 50;

    private static final int CLIENTS = 50;

    @Value("${local.server.port}")
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Test
    void exactlyOneBorrowerGetsTheBook() {
        try (HttpClient client = HttpClient.newHttpClient()) {
            for (int round = 0; round < ROUNDS; round++) {
                Book book = books.save(new Book("Dune", "Herbert"));
                long loansBefore = loans.count();
                URI uri = URI.create("http://localhost:" + port + "/books/" + book.getId() + "/loans");

                List<CompletableFuture<HttpResponse<Void>>> responses = new ArrayList<>();
                for (int i = 0; i < CLIENTS; i++) {
                    // A different borrower each time, so that the limit per borrower never causes the 409
                    HttpRequest request = HttpRequest.newBuilder(uri)
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(
                                    "{\"borrower\":\"reader-" + round + "-" + i + "\"}"))
                            .build();
                    responses.add(client.sendAsync(request, HttpResponse.BodyHandlers.discarding()));
                }
                List<Integer> statuses = responses.stream().map(response -> response.join().statusCode()).toList();

                List<Integer> expected = new ArrayList<>(Collections.nCopies(CLIENTS - 1, 409));
                expected.add(201);
                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans created in round %d", round).isEqualTo(loansBefore + 1);
            }
        }
    }
}
