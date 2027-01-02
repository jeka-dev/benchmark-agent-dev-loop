package library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Goes through a real server, so that requests are processed by its threads as in production. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 30;

    @LocalServerPort
    int port;
    @Autowired
    BookRepository books;
    @Autowired
    LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void onlyOneOfSimultaneousBorrowersGetsTheBook() {
        try (HttpClient client = HttpClient.newHttpClient()) {
            // A race doesn't show up every time, hence the repetitions
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Herbert")).getId();
                List<CompletableFuture<Integer>> responses = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    // A new name each time, so that the limit per borrower never applies
                    responses.add(borrow(client, bookId, "reader-" + round + "-" + i));
                }

                assertThat(responses.stream().map(CompletableFuture::join).toList())
                        .as("statuses of round %d", round)
                        .containsOnly(201, 409)
                        .containsOnlyOnce(201);
            }
        }
        assertThat(loans.count()).isEqualTo(ROUNDS);
    }

    private CompletableFuture<Integer> borrow(HttpClient client, long bookId, String borrower) {
        HttpRequest request = HttpRequest
                .newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\": \"" + borrower + "\"}"))
                .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.discarding()).thenApply(HttpResponse::statusCode);
    }
}
